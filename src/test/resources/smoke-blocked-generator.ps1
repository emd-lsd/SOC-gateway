param(
    [int] $Port = 18080
)

. "$PSScriptRoot\smoke-common.ps1"

$ErrorActionPreference = "Stop"
$root = Get-ProjectRoot
$gateway = $null
$generatorLog = "target\smoke-blocked-generator.out.log"

Push-Location $root
try {
    Assert-Infrastructure
    if (Test-Path $generatorLog) {
        Remove-Item -LiteralPath $generatorLog -Force
    }

    docker exec ob-redis redis-cli SET block:tpp:client_A 1 EX 60 | Out-Null
    docker exec ob-redis redis-cli SET block:tpp:client_B 1 EX 60 | Out-Null
    docker exec ob-redis redis-cli SET block:tpp:client_C 1 EX 60 | Out-Null

    $gateway = Start-GatewayForSmoke -Port $Port -OutLog "target\smoke-blocked-gateway.out.log" -ErrLog "target\smoke-blocked-gateway.err.log"

    Write-Host "[SMOKE] Running traffic generator against blocked clients"
    python traffic-generator\traffic_generator.py `
        --gateway-url "http://localhost:$Port" `
        --cycles 3 `
        --no-enable-attacks `
        --normal-min-delay 0.1 `
        --normal-max-delay 0.2 `
        --timeout 3 `
        --seed 1 | Tee-Object -FilePath $generatorLog

    if ($LASTEXITCODE -ne 0) {
        throw "Traffic generator failed"
    }

    $generatorOutput = Get-Content $generatorLog -Raw
    if ($generatorOutput -notmatch "\[BLOCKED\]") {
        throw "Generator did not log blocked responses"
    }

    Start-Sleep -Seconds 4
    Write-Host "[SMOKE] Kafka messages with response_status=403"
    $messages = Read-RawApiLogs -MaxMessages 50 -TimeoutMs 8000
    $messages | Select-String '"response_status":403'

    if (-not ($messages | Select-String '"response_status":403')) {
        throw "No response_status=403 message found in Kafka"
    }

    Write-Host "[SMOKE] Blocked generator smoke passed"
}
finally {
    Stop-SmokeProcess $gateway
    docker exec ob-redis redis-cli DEL block:tpp:client_A block:tpp:client_B block:tpp:client_C | Out-Null
    Pop-Location
}
