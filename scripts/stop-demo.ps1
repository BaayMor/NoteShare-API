<#
.SYNOPSIS
    Arrete la demo NoteShare (API, Prometheus, Grafana).
#>
$ErrorActionPreference = 'Continue'
$root = Split-Path -Parent $PSScriptRoot

Write-Host '== Arret de l API ==' -ForegroundColor Cyan
docker rm -f noteshare-api

Write-Host '== Arret du stack monitoring ==' -ForegroundColor Cyan
docker compose -f (Join-Path $root 'monitoring\docker-compose.yml') down

Write-Host 'Demo arretee.' -ForegroundColor Green
