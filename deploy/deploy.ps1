# Uso: .\deploy\deploy.ps1 -Que central|front|broker|keycloak|todo
param(
    [ValidateSet('central', 'front', 'broker', 'keycloak', 'todo')][string]$Que = 'todo'
)
$ErrorActionPreference = 'Stop'
$hub  = 'randomone777'
$root = Split-Path $PSScriptRoot -Parent
Set-Location $root

function Exec([scriptblock]$cmd) {
    & $cmd
    if ($LASTEXITCODE -ne 0) { throw "Fallo el comando: $cmd" }
}

if (git status --porcelain --untracked-files=no) {
    throw 'Hay cambios sin confirmar. Haga commit (o git stash) antes de desplegar.'
}
$version = (git rev-parse --short HEAD).Trim()
$proj = ((Split-Path $root -Leaf).ToLower() -replace '[^a-z0-9_-]', '')

function Publicar-Servicio([string]$servicio) {
    Exec { docker compose build $servicio }
    Exec { docker tag "$proj-$servicio" "$hub/carga-${servicio}:$version" }
    Exec { docker push "$hub/carga-${servicio}:$version" }
}

function Publicar-Front {
    # El backoffice importa pantallas del frontoffice, y esas pantallas
    # resuelven react desde frontoffice/node_modules. Hay que instalar
    # las dos apps antes de compilar, y compilar el frontoffice primero.
    foreach ($app in 'frontoffice', 'backoffice') {
        Push-Location (Join-Path $root $app)
        try { Exec { npm ci } } finally { Pop-Location }
    }
    foreach ($app in 'frontoffice', 'backoffice') {
        Push-Location (Join-Path $root $app)
        try { Exec { npm run build } } finally { Pop-Location }
    }
    $ctx = Join-Path $env:TEMP 'carga-front-ctx'
    Remove-Item -Recurse -Force $ctx -ErrorAction SilentlyContinue
    New-Item -ItemType Directory $ctx | Out-Null
    Copy-Item "$root\deploy\front\Dockerfile", "$root\deploy\front\default.conf" $ctx
    Copy-Item -Recurse "$root\frontoffice\dist" "$ctx\dist"
    Copy-Item -Recurse "$root\backoffice\dist" "$ctx\backoffice-dist"
    Exec { docker build -t "$hub/carga-front:$version" $ctx }
    Exec { docker push "$hub/carga-front:$version" }
}

function Publicar-Keycloak {
    # El realm (keycloak/carga-realm.json) viaja dentro de la imagen
    Exec { docker build -t "$hub/carga-keycloak:$version" (Join-Path $root 'keycloak') }
    Exec { docker push "$hub/carga-keycloak:$version" }
}

$servicios = if ($Que -eq 'todo') { @('central', 'front') } else { @($Que) }
foreach ($s in $servicios) {
    if ($s -eq 'front') { Publicar-Front } elseif ($s -eq 'keycloak') { Publicar-Keycloak } else { Publicar-Servicio $s }
}

Write-Host ''
Write-Host 'Listo. En el nodo ejecute:'
Write-Host "  ./deploy.sh $version $($servicios -join ' ')"
