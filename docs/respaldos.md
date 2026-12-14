# Respaldos de la base de datos (Sprint 5, TID-57)

Responsable: Ulises (backend / DBA).

## Respaldo automático

`docker compose up -d` levanta también el servicio `respaldo` (contenedor `tidesk-respaldo`), que corre `docker/respaldo.sh`:

- Saca un `pg_dump` en formato personalizado (`-Fc`) de `tidesk_db` al arrancar y luego cada `RESPALDO_INTERVALO_HORAS` horas (24 por defecto).
- Escribe primero un archivo `.parcial` y lo renombra solo si `pg_restore --list` lo puede leer: nunca queda un respaldo a medias con nombre de bueno.
- Borra los respaldos automáticos (`tidesk-auto-*.dump`) con más de `RESPALDO_RETENCION_DIAS` días (7 por defecto). Los manuales de `respaldo-demo.ps1` no se tocan.
- Usa la imagen `postgres:16`, la misma versión que la base, para que `pg_dump` sea compatible.

Los archivos quedan en la carpeta `respaldos/` del proyecto (ignorada por git), con nombre `tidesk-auto-AAAAMMDD-HHMM.dump` en UTC.

Ver la bitácora:

```bash
docker logs tidesk-respaldo
```

Ejemplo de salida:

```
2026-12-14T17:46:33Z [respaldo] Respaldo cada 24 h, retención de 7 días, en /respaldos
2026-12-14T17:46:33Z [respaldo] OK /respaldos/tidesk-auto-20261214-1746.dump (616 KB, 10019 tickets)
```

Cambiar la frecuencia o la retención en `.env`:

```
RESPALDO_INTERVALO_HORAS=12
RESPALDO_RETENCION_DIAS=14
```

Sacar un respaldo en este momento, sin esperar al siguiente:

```bash
docker compose run --rm -e RESPALDO_UNA_VEZ=1 respaldo
```

## Respaldo manual (demo)

```powershell
.\scripts\respaldo-demo.ps1 -Nombre antes-de-la-demo
```

## Restaurar

Detén la aplicación (`docker compose stop api`) y corre:

```powershell
.\scripts\restaurar-demo.ps1                                         # el más reciente
.\scripts\restaurar-demo.ps1 -Archivo .\respaldos\tidesk-auto-20261214-1746.dump
```

El script pide escribir `SI`, borra la base y la crea desde el respaldo. El respaldo incluye `flyway_schema_history`, así que al volver a arrancar la app Flyway no aplica nada otra vez. Después: `docker compose start api`.

## Corrección incluida

El PR #132 cambió el contenedor de la base a `tidesk-db` y el usuario a `tidesk`. `respaldo-demo.ps1` y `restaurar-demo.ps1` seguían apuntando a `tidesk-postgres` y `postgres`, así que fallaban; ahora usan los valores actuales por defecto.

## Pruebas hechas

- Respaldo de una base con 10 019 tickets: 616 KB, menos de 1 segundo.
- Restauración en una base vacía: los 10 019 tickets completos.
- Retención: borra un `tidesk-auto-*.dump` de hace 10 días y deja un respaldo manual de la misma antigüedad.
- Base inaccesible: registra el error, no deja archivo `.parcial` y reintenta en la siguiente corrida.
