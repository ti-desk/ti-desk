<#
.SYNOPSIS
    Restaura un respaldo de TI-Desk en el contenedor de PostgreSQL.

.DESCRIPTION
    BORRA la base actual y la vuelve a crear desde el respaldo. Detén la aplicación antes de
    correrlo. Sin -Archivo usa el respaldo más reciente de la carpeta "respaldos".

    Importante: las fechas de la semilla son relativas al momento en que se cargó. Un respaldo
    de hace varios días tendrá tickets más viejos (más vencidos). Para la demo conviene sacar
    el respaldo el mismo día y usar este script solo como plan B.

.EXAMPLE
    .\scripts\restaurar-demo.ps1
    .\scripts\restaurar-demo.ps1 -Archivo .\respaldos\tidesk-20261130-0800.dump
#>
param(
    [string]$Archivo = "",
    [string]$Contenedor = "tidesk-postgres",
    [string]$BaseDatos = "tidesk_db",
    [string]$Usuario = "postgres"
)

$ErrorActionPreference = "Stop"

$raiz = Split-Path -Parent $PSScriptRoot
if (-not $Archivo) {
    $ultimo = Get-ChildItem (Join-Path $raiz "respaldos") -Filter "*.dump" -ErrorAction SilentlyContinue |
        Sort-Object LastWriteTime -Descending | Select-Object -First 1
    if (-not $ultimo) { throw "No hay respaldos en la carpeta 'respaldos'. Corre primero respaldo-demo.ps1." }
    $Archivo = $ultimo.FullName
}
if (-not (Test-Path $Archivo)) { throw "No existe el archivo $Archivo" }

$confirmacion = Read-Host "Se BORRARÁ la base '$BaseDatos' y se restaurará desde $(Split-Path -Leaf $Archivo). Escribe SI para continuar"
if ($confirmacion -ne "SI") { Write-Host "Cancelado."; exit 0 }

$temporal = "/tmp/restaurar.dump"
docker cp $Archivo "${Contenedor}:$temporal"
if ($LASTEXITCODE -ne 0) { throw "No se pudo copiar el respaldo al contenedor. ¿Está arriba? (docker compose up -d)" }

docker exec $Contenedor dropdb -U $Usuario --if-exists --force $BaseDatos
docker exec $Contenedor createdb -U $Usuario $BaseDatos
docker exec $Contenedor pg_restore -U $Usuario -d $BaseDatos --no-owner $temporal
if ($LASTEXITCODE -ne 0) { throw "pg_restore falló." }
docker exec $Contenedor rm -f $temporal | Out-Null

$tickets = docker exec $Contenedor psql -U $Usuario -d $BaseDatos -tAc "SELECT count(*) FROM ticket"
Write-Host "Listo: base '$BaseDatos' restaurada ($tickets tickets). Ya puedes arrancar la app."
