# Prueba de carga con k6 (Sprint 5, S5-14)

Responsable: Brenda (QA). Issue #122. Los datos los pone Ulises (TID-56, perfil `carga`; ver `datos-prueba-carga.md`).

## Qué se mide

| Elemento | Valor |
|---|---|
| Meta del plan de pruebas | p95 < 500 ms con **10 000 tickets** y **20 usuarios concurrentes** |
| Endpoint principal | `GET /api/v1/tickets` (RF-05), página de 20, con filtros y orden variados |
| Endpoint opcional | `POST /api/v1/tickets` (RF-04), 5 usuarios, con `ESCENARIO=creacion` o `ambos` |
| Criterios de aprobación | p95 del listado < 500 ms, menos de 1 % de errores y más de 99 % de comprobaciones correctas |

Los umbrales están en el script: si no se cumplen, k6 termina con código distinto de cero.

> El issue #122 y la hoja del sprint dicen "10 000 activos". El plan de pruebas y la ficha de rol piden 10 000 **tickets**, y los datos de Ulises son tickets. El listado de activos no tiene paginación, así que no se usa como meta. Pendiente de confirmar con Fernando.

## Preparación

1. Levantar la base vacía con el perfil de carga (necesita el PR #145 de Ulises en la rama):

   ```powershell
   docker compose down -v
   $env:SPRING_PROFILES_ACTIVE="dev,carga"; docker compose up -d --build
   ```

2. Comprobar que hay 10 019 tickets (los 10 000 de carga y los 19 de la demo):

   ```powershell
   docker exec tidesk-db psql -U tidesk -d tidesk_db -c "SELECT count(*) FROM ticket;"
   ```

3. Tener la contraseña de los usuarios de carga (se comparte por el canal del equipo; **no se escribe en el repositorio**).

## Ejecución

Con k6 instalado:

```powershell
$env:CARGA_CONTRASENA="<contraseña>"
k6 run -e CARGA_CONTRASENA=$env:CARGA_CONTRASENA --summary-export=resumen-k6.json k6/listado-tickets.js
```

Sin instalar k6 (Docker Desktop; en Windows la API se alcanza por `host.docker.internal`):

```powershell
docker run --rm -i -v "${PWD}/k6:/k6" -e BASE_URL=http://host.docker.internal:8080 `
  -e CARGA_CONTRASENA=$env:CARGA_CONTRASENA grafana/k6 run /k6/listado-tickets.js
```

Variantes: `-e ESCENARIO=ambos` (listado y creación), `-e DURACION=5m`, `-e PAUSA=0` (sin pausa entre consultas: prueba de estrés, no de la meta).

## Consumo de recursos durante la corrida

Para la decisión de S5-05 (ajustar `RevisorSlaJob`) y el riesgo R-02, en otra terminal mientras corre k6:

```powershell
docker stats tidesk-api tidesk-db --format "{{.Name}} CPU {{.CPUPerc}} MEM {{.MemUsage}}"
```

Anotar el máximo de CPU y memoria de cada contenedor.

## Resultados

Se llena después de ejecutar. No se anotan valores sin corrida.

| Corrida | Fecha | Escenario | p95 listado | Errores | Resultado | CPU máx. api / db |
|---|---|---|---|---|---|---|
| 1 | | | | | | |

Si no cumple, registrar el defecto o la observación, con el plan de ejecución de la consulta (ver `planes-ejecucion-sprint5.md`), y repetir después de la corrección. Los resultados pasan al reporte de calidad del Sprint 5 (S5-17) y a Ulises.
