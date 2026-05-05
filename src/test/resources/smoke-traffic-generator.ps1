param(
    [int] $Port = 18080
)

. "$PSScriptRoot\smoke-common.ps1"

$ErrorActionPreference = "Stop"
$root = Get-ProjectRoot
$gateway = $null

Push-Location $root
try {
    Assert-Infrastructure
    docker exec ob-redis redis-cli DEL block:tpp:client_A block:tpp:client_B block:tpp:client_C | Out-Null

    $gateway = Start-GatewayForSmoke -Port $Port -OutLog "target\smoke-generator-gateway.out.log" -ErrLog "target\smoke-generator-gateway.err.log"

    Write-Host "[SMOKE] Running traffic generator with accelerated BOLA"
    python traffic-generator\traffic_generator.py `
        --gateway-url "http://localhost:$Port" `
        --cycles 8 `
        --attack-min-interval 1 `
        --attack-max-interval 1 `
        --attack-min-requests 5 `
        --attack-max-requests 8 `
        --normal-min-delay 0.1 `
        --normal-max-delay 0.2 `
        --timeout 3 `
        --seed 42

    if ($LASTEXITCODE -ne 0) {
        throw "Traffic generator failed"
    }

    Start-Sleep -Seconds 4
    Write-Host "[SMOKE] Kafka messages for client_A/client_B/client_C"
    $messages = Read-RawApiLogs -MaxMessages 500 -TimeoutMs 12000
    $messages | Select-String '"tpp_id":"client_[ABC]"'

    if (-not ($messages | Select-String '"tpp_id":"client_[ABC]"')) {
        throw "No traffic-generator messages found in Kafka"
    }
    if (-not ($messages | Select-String '/api/v1/accounts/[0-9]{3}')) {
        throw "No BOLA-like account id was found in Kafka messages"
    }

    Write-Host "[SMOKE] Traffic generator smoke passed"
}
finally {
    Stop-SmokeProcess $gateway
    docker exec ob-redis redis-cli DEL block:tpp:client_A block:tpp:client_B block:tpp:client_C | Out-Null
    Pop-Location
}
