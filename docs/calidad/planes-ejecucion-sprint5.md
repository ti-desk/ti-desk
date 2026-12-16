# Planes de ejecución del listado de tickets (Sprint 5, TID-56)

Responsable: Ulises (backend / DBA). Meta: **p95 < 500 ms** con 10 000 tickets y 20 usuarios concurrentes.

## Cómo se midió

- PostgreSQL 16 con las migraciones V1 a V5, la semilla demo y los datos de carga (10 019 tickets).
- Las consultas son las que genera `TicketSpecifications` para `GET /api/v1/tickets`, por rol, con página de 20.
- Cada consulta se corrió 60 veces con `EXPLAIN (ANALYZE)` variando el usuario o técnico; se reporta el p95 del tiempo de ejecución en la base.

## Resultados

| Consulta (página de 20) | Índice que usa | p95 |
|---|---|---|
| USUARIO: sus tickets, más recientes primero | `ix_ticket_creado_en` (recorrido inverso) | 0.3 ms |
| USUARIO: sus tickets filtrados por estado | `ix_ticket_creado_en` | 0.3 ms |
| USUARIO: count de sus tickets | `ix_ticket_solicitante` | 0.3 ms |
| TÉCNICO: sin asignar + los suyos, filtrado por estado | `ix_ticket_creado_en` | 0.7 ms |
| TÉCNICO: count (sin asignar + los suyos) | recorrido secuencial | 1.9 ms |
| ADMIN: CRÍTICOS vencidos por fecha límite | `ix_ticket_fecha_limite_sla` | 0.3 ms |
| ADMIN: orden por prioridad | ordenamiento en memoria | 6.4 ms |
| ADMIN: última página (offset 9 980) | `ix_ticket_creado_en` | 2.8 ms |

Todas quedan muy por debajo de la meta: la base aporta menos de 7 ms en el peor caso.

## Índices

Se probaron índices compuestos `(solicitante_id, creado_en DESC)` y `(tecnico_id, creado_en DESC)` en lugar de los simples. Los tiempos no cambiaron (diferencias de centésimas de milisegundo), así que **no se agregan**: cada índice extra hace más lenta la creación de tickets, que también entra en la prueba de carga. Los índices actuales (V2 y V5) son suficientes para 10 000 tickets.

Si la prueba con k6 muestra que la base sí es el cuello de botella, el siguiente candidato es el count del técnico (el único con recorrido secuencial).

## Cambios que sí se hicieron

1. **Sin JOIN a usuario en el listado.** `TicketSpecifications` filtraba por técnico con un `LEFT JOIN usuario` que no aportaba nada (la respuesta solo usa ids) y se repetía en la consulta de la página y en el count. Ahora filtra directo por `ticket.tecnico_id`. El p95 del count del técnico bajó de 4.9 ms a 1.9 ms.
2. **Sin log de SQL con el perfil `carga`.** `application.yml` tiene `show-sql: true` y `format_sql: true`: cada consulta se formatea e imprime en la consola, y esa escritura se hace de una en una entre los 20 usuarios concurrentes. El perfil `carga` lo apaga para medir la API y no el log.

Las relaciones del ticket ya son `LAZY` y la respuesta del listado solo usa los ids, así que no hay N+1: cada página son 2 consultas (página y count), más la del usuario autenticado en el filtro JWT.

## Pendiente para el reporte de Brenda

- Repetir la medición con los resultados de k6 en el entorno de pruebas.
- Hallazgo funcional (no de rendimiento): `sort=prioridad` ordena alfabéticamente (ALTA, BAJA, CRITICA, MEDIA) porque la prioridad se guarda como texto, no por severidad.
