$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

function New-Secret {
    $bytes = New-Object byte[] 24
    $random = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $random.GetBytes($bytes) }
    finally { $random.Dispose() }
    return -join ($bytes | ForEach-Object { $_.ToString('x2') })
}

if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    throw 'Install and start Docker Desktop first.'
}
docker info *> $null
if ($LASTEXITCODE -ne 0) { throw 'Start Docker Desktop and run this script again.' }

if (-not (Test-Path '.env')) {
    $adminPassword = New-Secret
    $databasePassword = New-Secret
    $internalSecret = New-Secret
    $jwtSecret = New-Secret
    @"
DATABASE_PASSWORD=$databasePassword
INTERNAL_SECRET=$internalSecret
JWT_SECRET=$jwtSecret
ADMIN_EMAIL=admin@example.com
ADMIN_PASSWORD=$adminPassword
PAYMENT_PUBLIC_URL=http://localhost:8000
"@ | Set-Content -Encoding ascii '.env'
    Write-Host "First login: admin@example.com"
    Write-Host "Admin password: $adminPassword"
}

docker compose up --build -d
if ($LASTEXITCODE -ne 0) { throw 'Docker Compose could not start the project. See the output above.' }

$deadline = (Get-Date).AddSeconds(120)
$checks = @('auth/health', 'courses/health', 'payments/health')
while ((Get-Date) -lt $deadline) {
    $ready = $true
    foreach ($check in $checks) {
        try {
            $result = Invoke-RestMethod -Uri "http://localhost:8000/$check" -TimeoutSec 3
            if ($result.status -ne 'UP') { $ready = $false }
        }
        catch { $ready = $false }
    }
    if ($ready) {
        Start-Process 'http://localhost:8000'
        exit 0
    }
    Start-Sleep -Seconds 2
}
throw 'Services did not become ready. See docker compose logs.'
