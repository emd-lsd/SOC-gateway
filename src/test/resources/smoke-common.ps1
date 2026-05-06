param()

$ErrorActionPreference = "Stop"

function Get-ProjectRoot {
    return (Resolve-Path (Join-Path $PSScriptRoot "..\..\..")).Path
}

function Test-DockerService {
    param(
        [Parameter(Mandatory = $true)]
        [string] $ServiceName
    )

    $state = docker inspect -f "{{.State.Running}}" $ServiceName 2>$null
    if ($LASTEXITCODE -ne 0 -or $state -ne "true") {
        throw "Docker container '$ServiceName' is not running. Start infrastructure with: docker compose up -d"
    }
}

function Assert-Infrastructure {
    Test-DockerService "ob-redis"
    Test-DockerService "ob-kafka"
    Test-DockerService "ob-kafka-ui"
}

function Import-DotEnvFile {
    param(
        [Parameter(Mandatory = $true)]
        [string] $Path
    )

    if (-not (Test-Path $Path)) {
        throw "Environment file was not found: $Path"
    }

    Get-Content $Path | ForEach-Object {
        $line = $_.Trim()
        if ([string]::IsNullOrWhiteSpace($line) -or $line.StartsWith("#")) {
            return
        }

        $parts = $line -split "=", 2
        if ($parts.Count -ne 2) {
            return
        }

        $name = $parts[0].Trim()
        $value = $parts[1].Trim().Trim('"').Trim("'")
        if (-not [string]::IsNullOrWhiteSpace($name)) {
            [Environment]::SetEnvironmentVariable($name, $value, "Process")
        }
    }
}

function Wait-Gateway {
    param(
        [Parameter(Mandatory = $true)]
        [string] $LogPath,

        [Parameter(Mandatory = $true)]
        [System.Diagnostics.Process] $Process,

        [int] $TimeoutSeconds = 80
    )

    for ($i = 0; $i -lt $TimeoutSeconds; $i++) {
        Start-Sleep -Seconds 1
        if (Test-Path $LogPath) {
            $content = Get-Content $LogPath -Raw
            if ($content -match "Started ObSecurityGatewayApplication") {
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
    throw "Gateway did not start in $TimeoutSeconds seconds"
}

function Start-GatewayForSmoke {
    param(
        [int] $Port = 18080,
        [string] $OutLog = "target\smoke-gateway.out.log",
        [string] $ErrLog = "target\smoke-gateway.err.log"
    )

    $root = Get-ProjectRoot
    Push-Location $root
    try {
        & .\mvnw.cmd -q -DskipTests package
        if ($LASTEXITCODE -ne 0) {
            throw "Maven package failed"
        }

        foreach ($file in @($OutLog, $ErrLog)) {
            if (Test-Path $file) {
                Remove-Item -LiteralPath $file -Force
            }
        }

        $process = Start-Process `
            -FilePath "java" `
            -ArgumentList @("-jar", "target\ob-security-gateway-0.0.1-SNAPSHOT.jar", "--server.port=$Port") `
            -WindowStyle Hidden `
            -PassThru `
            -RedirectStandardOutput $OutLog `
            -RedirectStandardError $ErrLog

        Wait-Gateway -LogPath $OutLog -Process $process
        return $process
    }
    finally {
        Pop-Location
    }
}

function Stop-SmokeProcess {
    param(
        [Parameter(Mandatory = $true)]
        [AllowNull()]
        [System.Diagnostics.Process] $Process
    )

    if ($null -ne $Process -and -not $Process.HasExited) {
        Stop-Process -Id $Process.Id -Force
    }
}

function Read-RawApiLogs {
    param(
        [int] $MaxMessages = 20,
        [int] $TimeoutMs = 8000
    )

    docker exec ob-kafka kafka-console-consumer.sh `
        --bootstrap-server localhost:9092 `
        --topic raw-api-logs `
        --from-beginning `
        --max-messages $MaxMessages `
        --timeout-ms $TimeoutMs
}
