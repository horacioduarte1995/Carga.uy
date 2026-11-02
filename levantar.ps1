# Levanta el stack de Docker y el front React (Vite).
# Uso, desde la raiz del repo:
#   .\levantar.ps1
#   .\levantar.ps1 -Build    # reconstruye las imagenes (la primera vez, o si cambio el back)
param(
    [switch]$Build
)

$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot

if (-not (Test-Path ".env")) {
    Copy-Item ".env.example" ".env"
    Write-Host ""
    Write-Host "Se creo .env a partir de .env.example."
    Write-Host "Completa al menos estas variables y volve a correr el script:"
    Write-Host "  BROKER_USER, BROKER_PASSWORD"
    Write-Host "  GUBUY_CLIENT_SECRET"
    Write-Host "  WEIGHING_NODE_API_KEY"
    Write-Host "  BACKOFFICE_ADMIN_PASSWORD, BACKOFFICE_AUTHORITY_PASSWORD"
    exit 1
}

$composeArgs = @("compose", "up", "-d")
if ($Build) {
    $composeArgs += "--build"
}

Write-Host "Levantando contenedores..."
& docker @composeArgs
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host ""
docker compose ps

Set-Location (Join-Path $PSScriptRoot "frontoffice")
if (-not (Test-Path "node_modules")) {
    Write-Host ""
    Write-Host "Instalando dependencias del front..."
    npm install
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}

Write-Host ""
Write-Host "Front en http://localhost:5173  (API en http://localhost:8080)"
npm run dev
