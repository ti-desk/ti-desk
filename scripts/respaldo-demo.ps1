<#
.SYNOPSIS
    Saca un respaldo de la base de TI-Desk desde el contenedor de PostgreSQL.

.DESCRIPTION
    Usa pg_dump en formato personalizado (-Fc) dentro del contenedor tidesk-postgres y copia
    el archivo a la carpeta "respaldos" del proyecto (ignorada por git). El respaldo incluye
    flyway_schema_history, así que al restaurarlo Flyway no vuelve a aplicar nada.

    Uso típico para la demo:
      1. docker compose down -v ; docker compose up -d
      2. Arrancar la app con SPRING_PROFILES_ACTIVE=dev para cargar la semilla y detenerla.
      3. .\scripts\respaldo-demo.ps1

.EXAMPLE
    .\scripts\respaldo-demo.ps1
    .\scripts\respaldo-demo.ps1 -Nombre antes-de-la-demo
#>
param(
    [string]$Contenedor = "tidesk-postgres",
    [string]$BaseDatos = "tidesk_db",
    [string]$Usuario = "postgres",
    [string]$Nombre = ""
)

$ErrorActionPreference = "Stop"

$raiz = Split-Path -Parent $PSScriptRoot
$carpeta = Join-Path $raiz "respaldos"
New-Item -ItemType Directory -Force -Path $carpeta | Out-Null

$sello = Get-Date -Format "yyyyMMdd-HHmm"
$archivo = if ($Nombre) { "tidesk-$Nombre-$sello.dump" } else { "tidesk-$sello.dump" }
$destino = Join-Path $carpeta $archivo
$temporal = "/tmp/$archivo"

Write-Host "Respaldando '$BaseDatos' del contenedor '$Contenedor'..."
docker exec $Contenedor pg_dump -U $Usuario -d $BaseDatos -Fc -f $temporal
if ($LASTEXITCODE -ne 0) { throw "pg_dump falló. ¿Está arriba el contenedor? (docker compose up -d)" }

docker cp "${Contenedor}:$temporal" $destino
if ($LASTEXITCODE -ne 0) { throw "No se pudo copiar el respaldo desde el contenedor." }
docker exec $Contenedor rm -f $temporal | Out-Null

$tickets = docker exec $Contenedor psql -U $Usuario -d $BaseDatos -tAc "SELECT count(*) FROM ticket"
$tamano = [math]::Round((Get-Item $destino).Length / 1KB, 1)
Write-Host "Listo: $destino ($tamano KB, $tickets tickets)"
