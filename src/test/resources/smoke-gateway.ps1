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
    docker exec ob-redis redis-cli DEL block:tpp:smoke_allowed block:tpp:smoke_blocked | Out-Null

    $gateway = Start-GatewayForSmoke -Port $Port -OutLog "target\smoke-gateway.out.log" -ErrLog "target\smoke-gateway.err.log"
    $baseUrl = "http://localhost:$Port"

    Write-Host "[SMOKE] Checking allowed request"
    $allowed = Invoke-RestMethod `
        -Uri "$baseUrl/api/v1/accounts/123" `
        -Headers @{ "X-TPP-ID" = "smoke_allowed" } `
        -TimeoutSec 10

    Write-Host "[SMOKE] Allowed response:" ($allowed | ConvertTo-Json -Compress)

    Write-Host "[SMOKE] Checking Redis block"
    docker exec ob-redis redis-cli SET block:tpp:smoke_blocked 1 EX 60 | Out-Null

    try {
        Invoke-WebRequest `
            -Uri "$baseUrl/api/v1/accounts/999" `
            -Headers @{ "X-TPP-ID" = "smoke_blocked" } `
            -TimeoutSec 10 | Out-Null
        throw "Expected 403, got success"
    }
    catch [System.Net.WebException] {
        $statusCode = [int] $_.Exception.Response.StatusCode
        if ($statusCode -ne 403) {
            throw "Expected 403, got $statusCode"
        }
        Write-Host "[SMOKE] Blocked response: 403"
    }

    Start-Sleep -Seconds 4
    Write-Host "[SMOKE] Kafka messages containing smoke clients"
    $messages = Read-RawApiLogs -MaxMessages 30 -TimeoutMs 8000
    $messages | Select-String "smoke_allowed|smoke_blocked"

    if (-not ($messages | Select-String '"tpp_id":"smoke_allowed"')) {
        throw "Kafka message for smoke_allowed was not found"
    }
    if (-not ($messages | Select-String '"tpp_id":"smoke_blocked"')) {
        throw "Kafka message for smoke_blocked was not found"
    }

    Write-Host "[SMOKE] Gateway smoke passed"
}
finally {
    Stop-SmokeProcess $gateway
    docker exec ob-redis redis-cli DEL block:tpp:smoke_allowed block:tpp:smoke_blocked | Out-Null
    Pop-Location
}
