param(
    [int] $GatewayPort = 18082,
    [int] $DecisionPort = 18083,
    [string] $DecisionMode = "mock-llm",
    [string] $TppId = "smoke_full_contour_client",
    [string] $EnvFile = ".env-llm",
    [string] $LlmModel = "openai/gpt-oss-20b:free",
    [string] $LlmBaseUrl = "https://openrouter.ai/api/v1"
)

. "$PSScriptRoot\smoke-common.ps1"

$ErrorActionPreference = "Stop"
$root = Get-ProjectRoot
$gateway = $null
$flinkJob = $null
$decisionEngine = $null

$gatewayOutLog = "target\smoke-full-gateway.out.log"
$gatewayErrLog = "target\smoke-full-gateway.err.log"
$flinkOutLog = "target\smoke-full-flink.out.log"
$flinkErrLog = "target\smoke-full-flink.err.log"
$decisionOutLog = "target\smoke-full-decision.out.log"
$decisionErrLog = "target\smoke-full-decision.err.log"

function Wait-LogPattern {
    param(
        [Parameter(Mandatory = $true)]
        [string] $LogPath,

        [Parameter(Mandatory = $true)]
        [System.Diagnostics.Process] $Process,

        [Parameter(Mandatory = $true)]
        [string] $Pattern,

        [int] $TimeoutSeconds = 90
    )

    for ($i = 0; $i -lt $TimeoutSeconds; $i++) {
        Start-Sleep -Seconds 1
        if (Test-Path $LogPath) {
            $content = Get-Content $LogPath -Raw
            if ($content -match $Pattern) {
                return
            }
        }
        if ($Process.HasExited) {
            break
        }
    }

    if (Test-Path $LogPath) {
        Get-Content $LogPath -Tail 160
    }
    throw "Pattern '$Pattern' was not found in $LogPath"
}

function Start-GatewayForFullSmoke {
    param(
        [int] $Port,
        [string] $RawTopic
    )

    & .\mvnw.cmd -q -DskipTests package
    if ($LASTEXITCODE -ne 0) {
        throw "Gateway package failed"
    }

    foreach ($file in @($gatewayOutLog, $gatewayErrLog)) {
        if (Test-Path $file) {
            Remove-Item -LiteralPath $file -Force
        }
    }

    $process = Start-Process `
        -FilePath "java" `
        -ArgumentList @(
            "-jar",
            "target\ob-security-gateway-0.0.1-SNAPSHOT.jar",
            "--server.port=$Port",
            "--security.audit.raw-api-logs-topic=$RawTopic"
        ) `
        -WindowStyle Hidden `
        -PassThru `
        -RedirectStandardOutput $gatewayOutLog `
        -RedirectStandardError $gatewayErrLog

    Wait-LogPattern -LogPath $gatewayOutLog -Process $process -Pattern "Started ObSecurityGatewayApplication"
    return $process
}

function Start-FlinkForFullSmoke {
    param(
        [string] $RawTopic,
        [string] $SecurityTopic
    )

    & .\mvnw.cmd -q -f .\flink-anomaly-detector\pom.xml package -DskipTests
    if ($LASTEXITCODE -ne 0) {
        throw "Flink anomaly detector package failed"
    }

    foreach ($file in @($flinkOutLog, $flinkErrLog)) {
        if (Test-Path $file) {
            Remove-Item -LiteralPath $file -Force
        }
    }

    $process = Start-Process `
        -FilePath "java" `
        -ArgumentList @(
            "-jar",
            "flink-anomaly-detector\target\flink-anomaly-detector-0.0.1-SNAPSHOT.jar",
            "--bootstrap-servers=localhost:9094",
            "--input-topic=$RawTopic",
            "--output-topic=$SecurityTopic",
            "--group-id=flink-full-smoke-$([guid]::NewGuid())",
            "--starting-offsets=latest",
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
        -RedirectStandardOutput $flinkOutLog `
        -RedirectStandardError $flinkErrLog

    Start-Sleep -Seconds 8
    if ($process.HasExited) {
        if (Test-Path $flinkErrLog) {
            Get-Content $flinkErrLog -Tail 160
        }
        throw "Flink job exited before full smoke data was produced"
    }
    return $process
}

function Start-DecisionEngineForFullSmoke {
    param(
        [int] $Port,
        [string] $SecurityTopic,
        [string] $Mode
    )

    & .\mvnw.cmd -q -f .\soc-decision-engine\pom.xml package -DskipTests
    if ($LASTEXITCODE -ne 0) {
        throw "SOC Decision Engine package failed"
    }

    foreach ($file in @($decisionOutLog, $decisionErrLog)) {
        if (Test-Path $file) {
            Remove-Item -LiteralPath $file -Force
        }
    }

    $process = Start-Process `
        -FilePath "java" `
        -ArgumentList @(
            "-jar",
            "soc-decision-engine\target\soc-decision-engine-0.0.1-SNAPSHOT.jar",
            "--server.port=$Port",
            "--soc.decision.mode=$Mode",
            "--soc.kafka.incidents-topic=$SecurityTopic",
            "--spring.kafka.consumer.group-id=soc-full-smoke-$([guid]::NewGuid().ToString('N').Substring(0, 8))"
        ) `
        -WindowStyle Hidden `
        -PassThru `
        -RedirectStandardOutput $decisionOutLog `
        -RedirectStandardError $decisionErrLog

    Wait-LogPattern -LogPath $decisionOutLog -Process $process -Pattern "partitions assigned"
    return $process
}

function Send-GatewayRequest {
    param(
        [string] $ClientId,
        [int] $AccountId,
        [int] $ExpectedStatus = 200
    )

    try {
        Invoke-WebRequest `
            -Uri "http://localhost:$GatewayPort/api/v1/accounts/$AccountId" `
            -Headers @{ "X-TPP-ID" = $ClientId } `
            -TimeoutSec 10 | Out-Null
        if ($ExpectedStatus -ne 200) {
            throw "Expected HTTP $ExpectedStatus for $ClientId, got 200"
        }
    }
    catch [System.Net.WebException] {
        $statusCode = [int] $_.Exception.Response.StatusCode
        if ($statusCode -ne $ExpectedStatus) {
            throw "Expected HTTP $ExpectedStatus for $ClientId, got $statusCode"
        }
    }
}

Push-Location $root
try {
    Assert-Infrastructure
    Test-DockerService "ob-postgres"
    if ($DecisionMode -like "llm*") {
        Import-DotEnvFile -Path (Join-Path $root $EnvFile)
        if ([string]::IsNullOrWhiteSpace($env:SOC_LLM_API_KEY)) {
            $env:SOC_LLM_API_KEY = $env:LLM_OPEN_ROUTER
        }
        if ([string]::IsNullOrWhiteSpace($env:SOC_LLM_API_KEY)) {
            throw "SOC_LLM_API_KEY or LLM_OPEN_ROUTER must be set for DecisionMode=$DecisionMode"
        }
        $env:SOC_LLM_MODEL = $LlmModel
        $env:SOC_LLM_BASE_URL = $LlmBaseUrl
    }

    $runId = [guid]::NewGuid().ToString("N").Substring(0, 8)
    $rawTopic = "raw-api-logs-full-$runId"
    $securityTopic = "security-incidents-full-$runId"

    Write-Host "[SMOKE] Creating isolated Kafka topics"
    docker exec ob-kafka kafka-topics.sh --bootstrap-server localhost:9092 --create --if-not-exists --topic $rawTopic --partitions 1 --replication-factor 1 | Out-Null
    docker exec ob-kafka kafka-topics.sh --bootstrap-server localhost:9092 --create --if-not-exists --topic $securityTopic --partitions 1 --replication-factor 1 | Out-Null
    docker exec ob-redis redis-cli DEL "block:tpp:$TppId" | Out-Null

    Write-Host "[SMOKE] Starting gateway, Flink and SOC Decision Engine"
    $gateway = Start-GatewayForFullSmoke -Port $GatewayPort -RawTopic $rawTopic
    $flinkJob = Start-FlinkForFullSmoke -RawTopic $rawTopic -SecurityTopic $securityTopic
    $decisionEngine = Start-DecisionEngineForFullSmoke -Port $DecisionPort -SecurityTopic $securityTopic -Mode $DecisionMode

    Write-Host "[SMOKE] Sending baseline traffic through gateway"
    foreach ($window in 1..3) {
        foreach ($account in 1..3) {
            Send-GatewayRequest -ClientId $TppId -AccountId $account
        }
        Start-Sleep -Seconds 6
    }

    Write-Host "[SMOKE] Sending BOLA spike through gateway"
    foreach ($account in 100..124) {
        Send-GatewayRequest -ClientId $TppId -AccountId $account
    }

    Start-Sleep -Seconds 6
    Send-GatewayRequest -ClientId "smoke_full_watermark_advancer" -AccountId 1

    Write-Host "[SMOKE] Waiting for Redis block key"
    $blocked = $false
    for ($i = 0; $i -lt 60; $i++) {
        Start-Sleep -Seconds 1
        $exists = docker exec ob-redis redis-cli EXISTS "block:tpp:$TppId"
        if ($exists -eq "1") {
            $blocked = $true
            break
        }
    }
    if (-not $blocked) {
        if (Test-Path $flinkOutLog) { Get-Content $flinkOutLog -Tail 160 }
        if (Test-Path $flinkErrLog) { Get-Content $flinkErrLog -Tail 160 }
        if (Test-Path $decisionOutLog) { Get-Content $decisionOutLog -Tail 160 }
        if (Test-Path $decisionErrLog) { Get-Content $decisionErrLog -Tail 160 }
        throw "Redis block key was not created by full contour"
    }

    Write-Host "[SMOKE] Checking gateway 403 after full contour decision"
    Send-GatewayRequest -ClientId $TppId -AccountId 777 -ExpectedStatus 403

    Write-Host "[SMOKE] Full contour smoke passed"
}
finally {
    Stop-SmokeProcess $decisionEngine
    Stop-SmokeProcess $flinkJob
    Stop-SmokeProcess $gateway
    docker exec ob-redis redis-cli DEL "block:tpp:$TppId" | Out-Null
    Pop-Location
}
