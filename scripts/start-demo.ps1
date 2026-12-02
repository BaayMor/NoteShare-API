<#
.SYNOPSIS
    Demarre la demo NoteShare : API + Prometheus + Grafana.
.EXAMPLE
    .\scripts\start-demo.ps1
    .\scripts\start-demo.ps1 -SkipMonitor
#>
param(
    [string]$ApiKey = 'demo-key',
    [switch]$SkipMonitor
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot

Write-Host '== Verification de Docker ==' -ForegroundColor Cyan
docker info *> $null
if ($LASTEXITCODE -ne 0) { throw 'Docker Desktop doit etre demarre.' }

Write-Host '== API NoteShare (port 8080) ==' -ForegroundColor Cyan
$exists = docker ps -a --filter 'name=^/noteshare-api$' --format '{{.Names}}'
if ($exists -eq 'noteshare-api') {
    docker start noteshare-api | Out-Null
} else {
    docker run -d --name noteshare-api -p 8080:8080 `
        -e NOTESHARE_API_KEY=$ApiKey `
        morrseck/noteshare-api:latest | Out-Null
}

if (-not $SkipMonitor) {
    Write-Host '== Prometheus (9090) + Grafana (3001) ==' -ForegroundColor Cyan
    docker compose -f (Join-Path $root 'monitoring\docker-compose.yml') up -d
}

Write-Host '== Attente de l API ==' -ForegroundColor Cyan
for ($i = 0; $i -lt 30; $i++) {
    try {
        $health = Invoke-RestMethod 'http://localhost:8080/actuator/health' -TimeoutSec 2
        if ($health.status -eq 'UP') { break }
    } catch { Start-Sleep -Seconds 2 }
}

if ($health.status -ne 'UP') { throw 'L API ne repond pas sur http://localhost:8080' }

Write-Host "API UP  -> http://localhost:8080" -ForegroundColor Green
Write-Host "Health  -> http://localhost:8080/actuator/health" -ForegroundColor Green
Write-Host "Metrics -> http://localhost:8080/actuator/prometheus" -ForegroundColor Green
if (-not $SkipMonitor) {
    Write-Host "Prometheus -> http://localhost:9090" -ForegroundColor Green
    Write-Host "Grafana    -> http://localhost:3001 (admin/admin)" -ForegroundColor Green
    Start-Process 'http://localhost:3001'
}

Write-Host "`nExemple PowerShell :" -ForegroundColor Yellow
Write-Host '$h = @{ "X-API-Key" = "demo-key"; "Content-Type" = "application/json" }'
Write-Host '$note = Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/notes -Headers $h -Body ''{"content":"demo","ttlMinutes":5}'''
Write-Host '$note.id'
