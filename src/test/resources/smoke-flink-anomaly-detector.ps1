param(
    [string] $BootstrapServers = "localhost:9094",
    [string] $TppId = "smoke_flink_client",
    [string] $InputTopic = "",
    [string] $OutputTopic = ""
)

. "$PSScriptRoot\smoke-common.ps1"

$ErrorActionPreference = "Stop"
$root = Get-ProjectRoot
$flinkJob = $null
$outLog = "target\smoke-flink.out.log"
$errLog = "target\smoke-flink.err.log"

function New-RawApiLogMessage {
    param(
        [Parameter(Mandatory = $true)]
        [string] $TppId,

        [Parameter(Mandatory = $true)]
        [datetime] $Timestamp,

        [Parameter(Mandatory = $true)]
        [int] $AccountId
    )

    $payload = [ordered]@{
        event_id = [guid]::NewGuid().ToString()
        timestamp = $Timestamp.ToUniversalTime().ToString("o")
        tpp_id = $TppId
        http_method = "GET"
        endpoint = "/api/v1/accounts/$AccountId"
        response_status = 200
    }

    return ($payload | ConvertTo-Json -Compress)
}

function Send-RawApiLogs {
    param(
        [Parameter(Mandatory = $true)]
        [string[]] $Messages,

        [Parameter(Mandatory = $true)]
        [string] $Topic
    )

    $processInfo = New-Object System.Diagnostics.ProcessStartInfo
    $processInfo.FileName = "docker"
    $processInfo.Arguments = "exec -i ob-kafka kafka-console-producer.sh --bootstrap-server localhost:9092 --topic $Topic"
    $processInfo.RedirectStandardInput = $true
    $processInfo.RedirectStandardOutput = $true
    $processInfo.RedirectStandardError = $true
    $processInfo.UseShellExecute = $false

    $process = [System.Diagnostics.Process]::Start($processInfo)
    foreach ($message in $Messages) {
        $process.StandardInput.WriteLine($message)
    }
    $process.StandardInput.Close()
    $process.WaitForExit()

    if ($process.ExitCode -ne 0) {
        $errorOutput = $process.StandardError.ReadToEnd()
        throw "Failed to produce raw-api-logs messages: $errorOutput"
    }
}

Push-Location $root
try {
    Assert-Infrastructure
    $runId = [guid]::NewGuid().ToString("N").Substring(0, 8)
    if ([string]::IsNullOrWhiteSpace($InputTopic)) {
        $InputTopic = "raw-api-logs-smoke-$runId"
    }
    if ([string]::IsNullOrWhiteSpace($OutputTopic)) {
        $OutputTopic = "security-incidents-smoke-$runId"
    }

    Write-Host "[SMOKE] Creating Kafka topics"
    docker exec ob-kafka kafka-topics.sh --bootstrap-server localhost:9092 --create --if-not-exists --topic $InputTopic --partitions 1 --replication-factor 1 | Out-Null
    docker exec ob-kafka kafka-topics.sh --bootstrap-server localhost:9092 --create --if-not-exists --topic $OutputTopic --partitions 1 --replication-factor 1 | Out-Null

    Write-Host "[SMOKE] Building Flink anomaly detector"
    & .\mvnw.cmd -q -f .\flink-anomaly-detector\pom.xml package -DskipTests
    if ($LASTEXITCODE -ne 0) {
        throw "Flink anomaly detector package failed"
    }

    foreach ($file in @($outLog, $errLog)) {
        if (Test-Path $file) {
            Remove-Item -LiteralPath $file -Force
        }
    }

    Write-Host "[SMOKE] Starting Flink job with short windows"
    $jarPath = "flink-anomaly-detector\target\flink-anomaly-detector-0.0.1-SNAPSHOT.jar"
    $flinkJob = Start-Process `
        -FilePath "java" `
        -ArgumentList @(
            "-jar", $jarPath,
            "--bootstrap-servers=$BootstrapServers",
            "--input-topic=$InputTopic",
            "--output-topic=$OutputTopic",
            "--group-id=flink-smoke-$([guid]::NewGuid())",
            "--starting-offsets=earliest",
            "--window-size=PT5S",
            "--window-slide=PT5S",
            "--watermark-out-of-orderness=PT1S",
            "--history-capacity=20",
            "--min-history-windows=3",
            "--min-absolute-increase=5",
            "--threshold=3.5"
        ) `
        -WindowStyle Hidden `
        -PassThru `
        -RedirectStandardOutput $outLog `
        -RedirectStandardError $errLog

    Start-Sleep -Seconds 8
    if ($flinkJob.HasExited) {
        if (Test-Path $errLog) {
            Get-Content $errLog -Tail 120
        }
        throw "Flink job exited before smoke data was produced"
    }

    Write-Host "[SMOKE] Producing baseline and BOLA spike events"
    $base = [datetime]::UtcNow.AddMinutes(1)
    $messages = New-Object System.Collections.Generic.List[string]

    foreach ($offset in @(1, 6, 11)) {
        foreach ($account in @(1, 2, 3)) {
            $messages.Add((New-RawApiLogMessage -TppId $TppId -Timestamp $base.AddSeconds($offset) -AccountId $account))
        }
    }

    foreach ($account in 100..124) {
        $messages.Add((New-RawApiLogMessage -TppId $TppId -Timestamp $base.AddSeconds(16) -AccountId $account))
    }

    $messages.Add((New-RawApiLogMessage -TppId "smoke_watermark_advancer" -Timestamp $base.AddSeconds(30) -AccountId 1))
    Send-RawApiLogs -Messages $messages.ToArray() -Topic $InputTopic

    Write-Host "[SMOKE] Waiting for security incident"
    Start-Sleep -Seconds 18

    $incidents = docker exec ob-kafka kafka-console-consumer.sh `
        --bootstrap-server localhost:9092 `
        --topic $OutputTopic `
        --from-beginning `
        --max-messages 20 `
        --timeout-ms 10000

    $matchingIncidents = $incidents | Select-String $TppId
    $matchingIncidents

    if (-not $matchingIncidents) {
        if (Test-Path $outLog) {
            Get-Content $outLog -Tail 120
        }
        if (Test-Path $errLog) {
            Get-Content $errLog -Tail 120
        }
        throw "security-incidents message for $TppId was not found"
    }

    Write-Host "[SMOKE] Flink anomaly detector smoke passed"
}
finally {
    Stop-SmokeProcess $flinkJob
    Pop-Location
}
