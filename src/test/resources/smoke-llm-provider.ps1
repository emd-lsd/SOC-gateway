param(
    [string] $EnvFile = ".env-llm",
    [string] $Model = "openai/gpt-oss-20b:free",
    [string] $BaseUrl = "https://openrouter.ai/api/v1"
)

$ErrorActionPreference = "Stop"
$root = (Resolve-Path (Join-Path $PSScriptRoot "..\..\..")).Path
$envPath = Join-Path $root $EnvFile
. "$PSScriptRoot\smoke-common.ps1"

Push-Location $root
try {
    Import-DotEnvFile -Path $envPath

    if ([string]::IsNullOrWhiteSpace($env:SOC_LLM_API_KEY)) {
        $env:SOC_LLM_API_KEY = $env:LLM_OPEN_ROUTER
    }
    if ([string]::IsNullOrWhiteSpace($env:SOC_LLM_API_KEY)) {
        throw "SOC_LLM_API_KEY or LLM_OPEN_ROUTER must be set in $EnvFile"
    }

    $env:RUN_LLM_PROVIDER_TESTS = "true"
    $env:SOC_LLM_BASE_URL = $BaseUrl
    $env:SOC_LLM_MODEL = $Model
    if ([string]::IsNullOrWhiteSpace($env:SOC_LLM_REFERER)) {
        $env:SOC_LLM_REFERER = "http://localhost"
    }
    if ([string]::IsNullOrWhiteSpace($env:SOC_LLM_TITLE)) {
        $env:SOC_LLM_TITLE = "ob-security-gateway"
    }

    Write-Host "[SMOKE] Calling LLM provider through OpenAI-compatible client"
    Write-Host "[SMOKE] baseUrl=$BaseUrl"
    Write-Host "[SMOKE] model=$Model"

    & .\mvnw.cmd `
        -f .\soc-decision-engine\pom.xml `
        -Dtest=OpenAiCompatibleDecisionClientProviderIT `
        test

    if ($LASTEXITCODE -ne 0) {
        throw "LLM provider smoke failed"
    }

    Write-Host "[SMOKE] LLM provider smoke passed"
}
finally {
    Pop-Location
}
