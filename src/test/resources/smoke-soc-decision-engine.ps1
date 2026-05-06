param(
    [int] $GatewayPort = 18080,
    [int] $DecisionPort = 18081,
    [string] $TppId = "smoke_stage4_client",
    [string] $DecisionMode = "mock-llm",
    [string] $EnvFile = ".env-llm",
    [string] $LlmModel = "openai/gpt-oss-20b:free",
    [string] $LlmBaseUrl = "https://openrouter.ai/api/v1"
)

. "$PSScriptRoot\smoke-common.ps1"

$ErrorActionPreference = "Stop"
$root = Get-ProjectRoot
$gateway = $null
$decisionEngine = $null
$decisionOutLog = "target\smoke-soc-decision-engine.out.log"
$decisionErrLog = "target\smoke-soc-decision-engine.err.log"

function Assert-Postgres {
    Test-DockerService "ob-postgres"
}

function Wait-DecisionEngine {
    param(
        [Parameter(Mandatory = $true)]
        [string] $LogPath,

        [Parameter(Mandatory = $true)]
        [System.Diagnostics.Process] $Process,

        [int] $TimeoutSeconds = 90
    )

    $started = $false
    for ($i = 0; $i -lt $TimeoutSeconds; $i++) {
        Start-Sleep -Seconds 1
        if (Test-Path $LogPath) {
            $content = Get-Content $LogPath -Raw
            if ($content -match "Started SocDecisionEngineApplication") {
                $started = $true
            }
            if ($started -and $content -match "partitions assigned") {
                return
            }
        }
        if ($Process.HasExited) {
            break
        }
    }

    if (Test-Path $LogPath) {
        Get-Content $LogPath -Tail 200
    }
    if (Test-Path $decisionErrLog) {
        Get-Content $decisionErrLog -Tail 200
    }
    throw "SOC Decision Engine did not start in $TimeoutSeconds seconds"
}

function Ensure-SecurityIncidentsTopic {
    docker exec ob-kafka kafka-topics.sh `
        --bootstrap-server localhost:9092 `
        --create `
        --if-not-exists `
        --topic security-incidents `
        --partitions 1 `
        --replication-factor 1 | Out-Null
}

function Start-DecisionEngineForSmoke {
    param(
        [int] $Port = 18081,
        [string] $Mode = "mock-llm"
    )

    Push-Location $root
    try {
        & .\mvnw.cmd -q -f .\soc-decision-engine\pom.xml -DskipTests package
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
                "--soc.kafka.consumer-enabled=true",
                "--spring.kafka.consumer.group-id=soc-decision-engine-smoke-$([guid]::NewGuid().ToString('N').Substring(0, 8))"
            ) `
            -WindowStyle Hidden `
            -PassThru `
            -RedirectStandardOutput $decisionOutLog `
            -RedirectStandardError $decisionErrLog

        Wait-DecisionEngine -LogPath $decisionOutLog -Process $process
        return $process
    }
    finally {
        Pop-Location
    }
}

function New-SecurityIncidentMessage {
    param(
        [Parameter(Mandatory = $true)]
        [string] $TppId
    )

    $payload = [ordered]@{
        incident_id = [guid]::NewGuid().ToString()
        tpp_id = $TppId
        timestamp = [datetime]::UtcNow.ToString("o")
        window_start = ([datetime]::UtcNow.AddSeconds(-20)).ToString("o")
        window_end = [datetime]::UtcNow.ToString("o")
        tripped_metric = "Unique_Account_IDs_Count"
        baseline_median = 3.0
        baseline_mad = 0.0
        current_window_value = 30.0
        calculated_robust_z_score = 4.5
        threshold = 3.5
        algorithm = "ROBUST_Z_SCORE_MEDIAN_MAD"
        history_windows_count = 3
        recent_endpoints_accessed = @("/api/v1/accounts/101", "/api/v1/accounts/102", "/api/v1/accounts/103")
    }

    return ($payload | ConvertTo-Json -Compress)
}

function Send-SecurityIncident {
    param(
        [Parameter(Mandatory = $true)]
        [string] $Message
    )

    $processInfo = New-Object System.Diagnostics.ProcessStartInfo
    $processInfo.FileName = "docker"
    $processInfo.Arguments = "exec -i ob-kafka kafka-console-producer.sh --bootstrap-server localhost:9092 --topic security-incidents"
    $processInfo.RedirectStandardInput = $true
    $processInfo.RedirectStandardOutput = $true
    $processInfo.RedirectStandardError = $true
    $processInfo.UseShellExecute = $false

    $process = [System.Diagnostics.Process]::Start($processInfo)
    $process.StandardInput.WriteLine($Message)
    $process.StandardInput.Close()
    $process.WaitForExit()

    if ($process.ExitCode -ne 0) {
        $errorOutput = $process.StandardError.ReadToEnd()
        throw "Failed to produce security incident: $errorOutput"
    }
}

Push-Location $root
try {
    Assert-Infrastructure
    Assert-Postgres
    Ensure-SecurityIncidentsTopic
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
    docker exec ob-redis redis-cli DEL "block:tpp:$TppId" | Out-Null

    $gateway = Start-GatewayForSmoke -Port $GatewayPort -OutLog "target\smoke-stage4-gateway.out.log" -ErrLog "target\smoke-stage4-gateway.err.log"
    $decisionEngine = Start-DecisionEngineForSmoke -Port $DecisionPort -Mode $DecisionMode

    Write-Host "[SMOKE] Producing synthetic security incident for $TppId; decision mode=$DecisionMode"
    $message = New-SecurityIncidentMessage -TppId $TppId
    Send-SecurityIncident -Message $message

    Write-Host "[SMOKE] Waiting for Redis block key"
    $blocked = $false
    for ($i = 0; $i -lt 40; $i++) {
        Start-Sleep -Seconds 1
        $exists = docker exec ob-redis redis-cli EXISTS "block:tpp:$TppId"
        if ($exists -eq "1") {
            $blocked = $true
            break
        }
    }
    if (-not $blocked) {
        if (Test-Path $decisionOutLog) { Get-Content $decisionOutLog -Tail 200 }
        if (Test-Path $decisionErrLog) { Get-Content $decisionErrLog -Tail 200 }
        throw "Redis block key was not created"
    }

    Write-Host "[SMOKE] Checking gateway 403 after decision"
    try {
        Invoke-WebRequest `
            -Uri "http://localhost:$GatewayPort/api/v1/accounts/777" `
            -Headers @{ "X-TPP-ID" = $TppId } `
            -TimeoutSec 10 | Out-Null
        throw "Expected 403, got success"
    }
    catch [System.Net.WebException] {
        $statusCode = [int] $_.Exception.Response.StatusCode
        if ($statusCode -ne 403) {
            throw "Expected 403, got $statusCode"
        }
        Write-Host "[SMOKE] Gateway returned 403"
    }

    Write-Host "[SMOKE] Checking PostgreSQL incident persistence"
    $countOutput = docker exec ob-postgres psql -U soc_admin -d openbanking_soc -t -c "select count(*) from incidents i join tpp_registry t on t.id = i.tpp_id where t.client_id = '$TppId';"
    $countText = ($countOutput | Where-Object { $_ -match "\d+" } | Select-Object -First 1).Trim()
    if ([int]$countText -lt 1) {
        throw "Incident row was not found in PostgreSQL"
    }

    Write-Host "[SMOKE] SOC Decision Engine smoke passed"
}
finally {
    Stop-SmokeProcess $decisionEngine
    Stop-SmokeProcess $gateway
    docker exec ob-redis redis-cli DEL "block:tpp:$TppId" | Out-Null
    Pop-Location
}
