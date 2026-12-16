#!/bin/sh
# Respaldo automático de la base de TI-Desk (Sprint 5, TID-57).
#
# Corre en el servicio "respaldo" de docker-compose (imagen postgres:16, la misma versión que
# la base, para que pg_dump sea compatible). Cada RESPALDO_INTERVALO_HORAS saca un pg_dump en
# formato personalizado (-Fc), verifica que se pueda leer y borra los respaldos automáticos con
# más de RESPALDO_RETENCION_DIAS días.
#
# Variables (las pone docker-compose):
#   PGHOST, PGPORT, PGDATABASE, PGUSER, PGPASSWORD  conexión a la base
#   RESPALDO_DIR              carpeta destino (por defecto /respaldos)
#   RESPALDO_INTERVALO_HORAS  cada cuántas horas (por defecto 24)
#   RESPALDO_RETENCION_DIAS   cuántos días se conservan (por defecto 7)
#   RESPALDO_UNA_VEZ          si vale 1, saca un solo respaldo y termina
#
# El respaldo incluye flyway_schema_history, así que al restaurarlo Flyway no vuelve a aplicar
# nada. Se restaura con scripts/restaurar-demo.ps1 -Archivo <ruta del .dump>.

set -eu

DIR="${RESPALDO_DIR:-/respaldos}"
INTERVALO_HORAS="${RESPALDO_INTERVALO_HORAS:-24}"
RETENCION_DIAS="${RESPALDO_RETENCION_DIAS:-7}"
UNA_VEZ="${RESPALDO_UNA_VEZ:-0}"

log() {
    echo "$(date -u '+%Y-%m-%dT%H:%M:%SZ') [respaldo] $*"
}

respaldar() {
    sello="$(date -u '+%Y%m%d-%H%M')"
    destino="$DIR/tidesk-auto-$sello.dump"
    temporal="$destino.parcial"

    # Se escribe primero a un archivo .parcial y se renombra al final: si pg_dump falla a la
    # mitad, nunca queda un .dump incompleto que parezca bueno.
    if ! pg_dump -Fc -f "$temporal"; then
        rm -f "$temporal"
        log "ERROR: pg_dump falló; se reintenta en la siguiente corrida"
        return 1
    fi
    if ! pg_restore --list "$temporal" > /dev/null; then
        rm -f "$temporal"
        log "ERROR: el respaldo no se puede leer con pg_restore; se descartó"
        return 1
    fi
    mv "$temporal" "$destino"

    tickets="$(psql -tAc 'SELECT count(*) FROM ticket' 2>/dev/null || echo '?')"
    log "OK $destino ($(du -k "$destino" | cut -f1) KB, $tickets tickets)"

    # Retención: solo toca los respaldos automáticos, nunca los manuales de respaldo-demo.ps1.
    find "$DIR" -maxdepth 1 -name 'tidesk-auto-*.dump' -mtime +"$RETENCION_DIAS" -print \
        | while read -r viejo; do
            rm -f "$viejo"
            log "Borrado por retención ($RETENCION_DIAS días): $viejo"
        done
    return 0
}

mkdir -p "$DIR"

until pg_isready -q; do
    log "Esperando a la base en ${PGHOST:-localhost}:${PGPORT:-5432}..."
    sleep 5
done

if [ "$UNA_VEZ" = "1" ]; then
    respaldar
    exit $?
fi

log "Respaldo cada $INTERVALO_HORAS h, retención de $RETENCION_DIAS días, en $DIR"
while true; do
    respaldar || true
    sleep "$((INTERVALO_HORAS * 3600))"
done
