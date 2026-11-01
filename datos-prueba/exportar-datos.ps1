# Exporta los datos de Postgres, sin el esquema, a datos-prueba.sql.
# Hay que tener el stack levantado: el contenedor se llama postgres.
# Uso, desde cualquier carpeta: .\datos-prueba\exportar-datos.ps1
$ErrorActionPreference = "Stop"

$destino = Join-Path $PSScriptRoot "datos-prueba.sql"
Write-Host "Exportando datos a $destino ..."

$proceso = Start-Process -FilePath "docker" -ArgumentList @(
    "exec", "postgres", "sh", "-c",
    'pg_dump --data-only --no-owner --no-privileges -U "$POSTGRES_USER" "$POSTGRES_DB"'
) -RedirectStandardOutput $destino -NoNewWindow -Wait -PassThru

if ($proceso.ExitCode -ne 0) {
    exit $proceso.ExitCode
}

Write-Host "Listo."
