# Datos para la prueba de carga (Sprint 5, TID-56)

Responsable: Ulises (backend / DBA). Los usa Brenda en la prueba con k6 y Yahir en el entorno de pruebas.

Meta del Sprint 5: **p95 < 500 ms** en el listado y la creación de tickets con **10 000 tickets** y **20 usuarios concurrentes**.

## Cómo cargarlos

Los datos están en `src/main/resources/db/seed-carga/R__prueba_carga_tickets.sql` y solo se aplican con el perfil `carga` (junto con `dev`, que trae los usuarios y activos demo):

```bash
docker compose down -v                       # base vacía
SPRING_PROFILES_ACTIVE=dev,carga docker compose up -d
```

En PowerShell:

```powershell
docker compose down -v
$env:SPRING_PROFILES_ACTIVE="dev,carga"; docker compose up -d
```

Sin el perfil `carga` no se carga nada: las migraciones normales (`db/migration`) y el entorno desplegado no cambian. La carga tarda alrededor de un segundo y solo se hace una vez (si ya existe `carga.usuario01` no vuelve a insertar).

## Qué contiene

| Dato | Cantidad |
|---|---|
| Usuarios `carga.usuario01` a `carga.usuario20` (rol USUARIO) | 20 |
| Técnicos `carga.tecnico01` a `carga.tecnico05` (rol TECNICO) | 5 |
| Tickets de carga | 10 000 (más los 19 de la demo) |
| Renglones de historial de estados | ≈ 35 000 |
| Comentarios de primera respuesta | ≈ 7 000 |

La contraseña de los usuarios de carga es la misma de los usuarios demo (se comparte por el canal del equipo, no en el repositorio). Así k6 puede iniciar sesión con 20 usuarios distintos, uno por usuario virtual; cada uno ve unos 500 tickets propios.

Reparto de los tickets:

| Estado | % | Prioridad | % |
|---|---|---|---|
| ABIERTO | 15 | CRÍTICA | 10 |
| ASIGNADO | 10 | ALTA | 20 |
| EN_PROCESO | 15 | MEDIA | 40 |
| EN_ESPERA | 5 | BAJA | 30 |
| RESUELTO | 10 | | |
| CERRADO | 40 | | |
| CANCELADO | 5 | | |

Los abiertos incluyen tickets a tiempo, en riesgo y vencidos; las 6 categorías van repartidas por igual y el 60 % de los tickets está ligado a un activo.

## Reglas que respetan

- Folio `TID-AAAA-NNNNN` desde `folio_secuencia`, igual que `GeneradorFolio`: los tickets que cree k6 siguen el consecutivo.
- `fecha_limite_sla` y las marcas de vencido / en riesgo (80 %) con la regla de `CalculadoraSla`.
- Solo transiciones permitidas por la máquina de estados; el historial de cada ticket termina en su estado actual.
- Los RESUELTO llevan menos de 4 días resueltos, para que el cierre automático (RF-09) no cierre miles de tickets ni mande correos al arrancar.
- Ningún ticket apunta a un activo dado de baja (CP-058).
- Los datos son deterministas (no usan `random()`), así que cada corrida de la prueba parte de la misma base.

`DatosCargaTest` comprueba estas reglas en el pipeline.
