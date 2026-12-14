# TI-Desk · Reporte de calidad del Sprint 3

- **Documento:** Reporte de calidad del Sprint 3 (semanas 7–8, Release v0.5.0)
- **Responsable:** Brenda Nashelly Gómez Reyes, QA
- **Respaldo:** Yahir Antonio Bautista Ramirez, DevOps / SRE
- **Referencia:** Plan de pruebas v1.1.3, secciones 5, 6.3, 8 y 9; documento de tareas por integrante (Sprint 3)
- **Corte de datos:** 29/11/2026. Ejecución de referencia sobre `main` en `5d7296d` (ya con el inventario, PR #33) más los PR de QA del sprint (#99, #100, #102, #104 y #109) combinados. Al corte, `main` ya incluye además el #102 y el #92 (`6af5e2f`)
- **Fecha de elaboración:** 29/11/2026
- **Estado:** cerrado (v1.0) el 06/12/2026. Todos los PR de QA del sprint ya están integrados en `main`. Los datos de cobertura y de pruebas son los del corte del 29/11/2026.
- **Evidencia:** [salida de `mvnw verify`](evidencias/sprint3-mvn-verify.txt), la ejecución de casos de la sección 7.2 y los PR #99, #100, #102, #104, #105 y #109

---

## 1. Resumen ejecutivo

- Entraron a `main` el cálculo del SLA (RF-10 con el PR #89 y RF-11 con el PR #90, de Fernando), el inventario de activos (RF-13, PR #33, de Melissa) y la semilla y los respaldos para la demo (PR #91 y #94, de Ulises).
- QA completó **todas sus tareas del Sprint 3 que no dependen de terceros**: pruebas de integración del SLA, prueba de punta a punta, verificación del 100 % de los endpoints protegidos (ya con los de activos), pruebas de integración del inventario, cobertura sin exclusiones de entidades y la parte de QA de la matriz de trazabilidad. Están en 6 PR (sección 12).
- Con esos PR, la suite tiene **464 pruebas: 463 pasan y 1 está desactivada** hasta que se corrija el defecto D-07. Son 190 unitarias, 75 de rebanada y 199 de integración con Testcontainers, con `BUILD SUCCESS`. Al cierre del Sprint 2 eran 313.
- La cobertura de líneas del gate es de **96.7 %** (umbral: 60 %), **sin excluir ninguna entidad**. La capa de servicio está en **99.2 %**.
- QG-3 sigue en 0: SpotBugs sin hallazgos y Checkstyle sin violaciones.
- **Defecto nuevo D-07:** dar de alta un activo con una etiqueta repetida responde **500** en lugar de 409. Además, **RF-13 está incompleto**: el PR #33 trae el alta, la lista y el detalle, pero no la edición, la baja lógica ni la búsqueda (O-07). Sigue abierto el **D-06** (falta el paso del `.env` en el README).
- **Bloqueado:** la prueba de clonado (CP-046) espera la corrección de D-06.

---

## 2. Objetivos de QA del sprint

| Objetivo (documento de tareas, Sprint 3) | Estado | Evidencia |
| :--- | :--- | :--- |
| Prueba de integración de punta a punta: registro, login, crear ticket, asignar, cambiar estado y verificar historial | Hecho, integrado | PR #100 (TID-37): 2 pruebas, todo por la API real |
| Pruebas de SLA: fecha límite por prioridad, recálculo al cambiar la prioridad y el job de vencidos | Hecho, integrado | PR #99 (TID-36): 21 pruebas, CP-026 a CP-033 |
| Confirmar que el 100 % de los endpoints esté protegido (con Sashi) | Hecho, integrado | PR #102 (TID-38): 58 pruebas sobre los 14 endpoints, incluidos los 3 de activos que pidió Sashid en su revisión |
| Cobertura ≥ 60 % | Hecho, integrado | 96.7 % sin excluir ninguna entidad; PR #104 (TID-39) |
| Completar con Melisa la parte del parcial de la matriz de trazabilidad | Hecho, integrado | PR #105 (TID-40): 42 de 52 escenarios del parcial con prueba automatizada (sección 7) |
| Ejecutar la prueba de `docker compose up` en una máquina limpia (CP-046) | Bloqueado | Espera la corrección de D-06 (issue #96) |
| Pruebas del inventario de activos (arrastre del Sprint 2) | Hecho, integrado | PR #109 (TID-42): 17 pruebas sobre lo que entró con el #33; encontraron D-07 |
| Entregar el reporte de calidad del sprint | Hecho | Este documento |

Arrastre del Sprint 2, también entregado en este periodo: reporte de calidad del Sprint 2 (PR #95, aprobado), verificación de entorno v0.6 con los 6 integrantes en todos los criterios (PR #97) y plan de pruebas v1.1.3 (PR #98).

---

## 3. Quality gates

| # | Gate | Umbral | Estado al 29/11/2026 |
| :--- | :--- | :--- | :--- |
| QG-1 | Compilación y pruebas | 100 % en verde | Activo en CI. 424 de 424 en `main` (con el #102 integrado); 463 de 464 con los PR de QA (1 desactivada por D-07) |
| QG-2 | Cobertura de líneas (JaCoCo) | ≥ 60 % parcial; ≥ 80 % en servicios (final) | Activo: 96.7 % en el gate y 99.2 % en servicios. Con el PR #104 ya no se excluye ninguna entidad (sección 5) |
| QG-3 | Análisis estático | Sin bloqueantes ni críticos | Activo desde el PR #43: SpotBugs y Checkstyle rompen el build; 0 hallazgos |
| QG-4 | Dependencias e imagen | Sin vulnerabilidades críticas ni altas | En curso: Dependabot activo (PR #66, #67, #84 y #85 integrados); Trivy en el Sprint 4 |
| QG-5 | Revisión de código | ≥ 1 aprobación de otro integrante | Activo. Ver las observaciones 1 y 3 de la sección 9 |

---

## 4. Pruebas

Ejecución de referencia: `./mvnw -B clean verify` el 29/11/2026, con Testcontainers y `postgres:16`, sobre `main` (`5d7296d`) con los PR #99, #100, #102, #104 y #109 combinados. Resultado: 463 de 464 (1 desactivada por D-07), `BUILD SUCCESS` en 2 min 6 s, todas las reglas de cobertura cumplidas, 0 hallazgos de SpotBugs y 0 violaciones de Checkstyle. Cada uno de esos PR también pasa solo sobre `main` (387, 368, 424, 366 y 383 pruebas). La salida está en [`evidencias/sprint3-mvn-verify.txt`](evidencias/sprint3-mvn-verify.txt).

### 4.1 Por nivel de la pirámide

| Nivel | Clases | Pruebas | Proporción | Tiempo |
| :--- | ---: | ---: | ---: | ---: |
| Unitarias (JUnit 5 + Mockito) | 18 | 190 | 41 % | ≈ 3 s |
| Rebanada (`@WebMvcTest`) | 6 | 75 | 16 % | ≈ 3 s |
| Integración (`@SpringBootTest` + Testcontainers) | 14 | 199 | 43 % | ≈ 66 s |
| **Total** | **38** | **464** | Fallas: 0; desactivada: 1 | |

| Métrica | Valor | Meta del plan |
| :--- | :--- | :--- |
| Pruebas que pasan | 463 de 464 (1 desactivada por D-07) | 100 % |
| Proporción de unitarias | 41 % (57 % si se suman las de rebanada) | ≥ 70 % |
| Suite unitaria | ≈ 3 s | < 10 s |
| Pruebas nuevas desde el Sprint 2 | 151 (de 313 a 464): 98 de integración de QA, 35 unitarias del SLA (Fernando), 14 del inventario (Melissa: 5 unitarias y 9 de integración) y 4 de la semilla (Ulises) | — |

**Evaluación de QA:** la proporción de unitarias bajó del 48 % al 41 %, y por primera vez hay más pruebas de integración que unitarias. Tiene explicación: las tareas de QA de este sprint son de integración por definición (plan, sección 3), y la prueba de protección por sí sola suma 58 casos. Aun así, la pirámide se está aplanando: si se cuentan las de rebanada, la base sigue siendo mayor (57 % frente a 43 %), pero ya no por mucho. Los módulos nuevos sí llegaron con sus unitarias (35 del SLA y 5 del inventario), como pedía la acción B-06. Para los Sprints 4 a 6: las notificaciones y los indicadores deben llegar con sus unitarias, y QA dejará de sumar integración para lo que ya se pueda probar con `@WebMvcTest` (acción C-08).

### 4.2 Pruebas de integración nuevas del sprint

| Clase | Requisito / caso | Pruebas | PR |
| :--- | :--- | ---: | :--- |
| `SlaIntegracionTest` | RF-10, RF-11 (CP-026 a CP-033) | 21 | #99 |
| `FlujoCompletoIntegracionTest` | Punta a punta, RF-01 a RF-08 y RF-10 | 2 | #100 |
| `ProteccionEndpointsIntegracionTest` | CP-041 a CP-043 en los 14 endpoints | 58 | #102 |
| `InventarioIntegracionTest` | RF-13 (CP-034, CP-035, CP-039, CP-040, CP-042, CP-051, CP-052 y CP-057) | 17 (1 desactivada por D-07) | #109 |

Casos que solo se pueden comprobar en integración y que ya están automatizados:

- **CP-028:** si se cambia `politica_sla` en la base, el siguiente ticket usa el valor nuevo (10.5 h en lugar de 24 h). Confirma que el plazo no está fijo en el código.
- **CP-029, CP-031 y CP-032:** con un `Clock` fijo y la base real, el revisor marca vencido un segundo después del límite (no en el segundo exacto), en riesgo al 80 % exacto (no un segundo antes) y no vuelve a guardar un ticket que no cambió (`@Version` igual en la segunda corrida). No hace falta esperar 5 minutos.
- **Punta a punta:** el ADMIN convierte a un usuario recién registrado en técnico por la API, y el historial final registra 7 cambios con el autor correcto de cada uno (solicitante, técnico o ADMIN).
- **Inventario de endpoints:** la prueba compara su lista con los endpoints que Spring registra al arrancar. Si alguien agrega un endpoint sin incluirlo en la prueba, el build falla. Funcionó en cuanto entró el #33: obligó a cubrir los 3 endpoints de activos, como señaló Sashid en su revisión.
- **D-07:** solo con la base real se ve que una etiqueta repetida rompe la restricción `UNIQUE` y termina en un 500. Las pruebas unitarias del #33 usan un repositorio simulado y no lo detectan.

### 4.3 Comprobación de que las pruebas detectan errores

Antes de abrir los PR, metí defectos a propósito, sin integrarlos, y confirmé que alguna prueba fallara:

| Defecto sembrado | Pruebas que fallaron |
| :--- | :--- |
| `CalculadoraSla` marca vencido en el segundo exacto del límite (`!isBefore` en lugar de `isAfter`) | CP-029 (límite exacto) |
| Riesgo al 79 % en lugar del 80 % | CP-031 (un segundo antes del 80 %) |
| Quitar `@PreAuthorize` de `GET /api/v1/usuarios` | Los dos casos de 403 (USUARIO y TECNICO) |
| Borrar un endpoint del inventario de la prueba de protección | La comparación con los endpoints de Spring |

Después regresé el código a como estaba.

---

## 5. Cobertura

| Medición (29/11/2026, con los PR de QA) | Líneas | Ramas |
| :--- | :--- | :--- |
| Gate de JaCoCo (sin excluir ninguna entidad, PR #104) | 96.7 % (760 de 786) | 91.8 % (201 de 219) |
| Reporte global, incluidos `config` y `dto` | 96.6 % (833 de 862) | 90.9 % (219 de 241) |
| Capa de servicio (6 clases `*Service`) | 99.2 % (249 de 251) | 92.9 % (118 de 127) |

| Clase | Líneas | Ramas |
| :--- | :--- | :--- |
| `TicketService` | 100 % | 92.9 % |
| `ComentarioService` | 100 % | 100 % |
| `UsuarioService` | 100 % | 87.5 % |
| `AuthService` | 100 % | 100 % |
| `JwtService` | 92.6 % | 75.0 % |
| `ActivoService` (nueva) | 100 % | 100 % |
| `CalculadoraSla` (nueva) | 100 % | 100 % |
| `RevisorSlaJob` (nueva) | 81.6 % | 85.7 % |

**Evaluación de QA:** se cumplió la acción B-01, y fue más allá: con el inventario integrado, `Activo` también tiene lógica probada (93.8 %), así que el PR #104 quita las 5 exclusiones de entidades. `Ticket` (96.6 %), `HistorialEstado` (87.5 %), `Comentario` (100 %), `PoliticaSla` (80 %) y `Activo` ya cuentan para el gate. Solo con ese cambio sobre `main`, el gate queda en 96.3 %. Lo que no cubre `RevisorSlaJob` es el registro en el log; su lógica está cubierta.

---

## 6. Defectos y observaciones

**Defectos (`bug`):** 1 nuevo en el sprint (D-07). Siguen abiertos 2.

| ID | Defecto | Severidad | Cómo se detectó | Estado |
| :--- | :--- | :--- | :--- | :--- |
| D-06 | Siguiendo el README, la aplicación no arranca: falta el paso de crear el `.env` con `JWT_SECRET`, `ADMIN_EMAIL` y `ADMIN_PASSWORD` (issue #96) | Alta | Verificación de arranque de QA (Sprint 2) | Abierto (Yahir). Bloquea la prueba de clonado (CP-046) |
| D-07 | `POST /api/v1/activos` con una etiqueta de inventario repetida responde **500 Internal Server Error**, sin ProblemDetail, en lugar de 409 (CP-035). La base rechaza el duplicado, así que no se guarda nada, pero el cliente recibe un error genérico | Media | Pruebas de integración del inventario con PostgreSQL real (QA, 29/11) | Abierto (Melissa, issue #106). La prueba de regresión está lista y desactivada. La PO decidió que, para el MVP, la etiqueta distinga mayúsculas y minúsculas |

**Observaciones nuevas (registradas como issue en cuanto se detectaron, acción B-02):**

| ID | Observación | Impacto | Decide | Estado |
| :--- | :--- | :--- | :--- | :--- |
| O-05 | `POST /tickets` responde `creadoEn` y `fechaLimiteSla` con nanosegundos, pero PostgreSQL los guarda con microsegundos y redondea; un `GET` posterior devuelve un valor distinto en menos de 1 µs (issue #101) | Bajo: no afecta el SLA; un cliente que compare las fechas verá que no coinciden | Ulises | En corrección: PR #111 (`Clock` de microsegundos). QA pidió cambios: el registro de usuario todavía responde `creadoEn` con nanosegundos, porque `Usuario` toma la hora sin el `Clock` |
| O-06 | `TicketController` y `ComentarioController` no usan `@PreAuthorize`, aunque el CONTRIBUTING lo pide en todo endpoint; la autorización por rol está en los servicios (issue #103) | Bajo: no hay hueco de seguridad (la prueba de TID-38 lo confirma); es de consistencia | Sashid | Abierta |
| O-07 | RF-13 está incompleto: el PR #33 trae alta, lista y detalle, pero no la edición, la baja lógica ni la búsqueda por etiqueta o número de serie (el filtro `?etiqueta=` se ignora y devuelve toda la lista) | Alto: RF-13 es M y entra en los criterios del Release v0.5.0; deja 8 escenarios del parcial sin poder probarse | Melissa (PO) / Fernando | Abierta (issue #107). Decisión de la PO (29/11): intentar completarlo antes de la etiqueta v0.5.0; si no se alcanza, pasa al Sprint 4 y se documenta en el acta de cierre |

**Observaciones del Sprint 2 que siguen abiertas:** O-01 (comentario interno como primera respuesta del SLA, #78), O-02 (dos transiciones fuera de la tabla 7.2, #79), O-03 (`Location` en comentarios, #80) y O-04 (orden por prioridad, #81). Ver la acción B-04 en la sección 10.

---

## 7. Trazabilidad requisito → prueba

| Requisito | Casos del plan | Prueba de integración automatizada | Estado |
| :--- | :--- | :--- | :--- |
| RF-01 a RF-03 | CP-001 a CP-009 | `AutenticacionIntegracionTest`, `UsuarioAdministracionIntegracionTest`; además punta a punta | En `main` |
| RF-04 y RF-05 | CP-010 a CP-016, CP-040 y CP-049 | `TicketIntegracionTest`, `TicketFlujoIntegracionTest` | En `main` |
| RF-06 a RF-08 | CP-017 a CP-025 y CP-050 | `TicketFlujoIntegracionTest`, `ComentarioIntegracionTest` | En `main` |
| RF-10 Fecha límite del SLA | CP-026 a CP-028 y CP-033 | `SlaIntegracionTest` (unitarias en `main`: `CalculadoraSlaTest`, `TicketServicePrioridadTest`) | En revisión (PR #99) |
| RF-11 Revisión de vencidos | CP-029 a CP-032 | `SlaIntegracionTest` (unitaria en `main`: `RevisorSlaJobTest`) | En revisión (PR #99) |
| Seguridad transversal | CP-041 a CP-043 | `ProteccionEndpointsIntegracionTest` | En revisión (PR #102) |
| RF-13 Inventario de activos | CP-034, CP-039, CP-040, CP-042, CP-051, CP-052 y CP-057 | `InventarioIntegracionTest` (y `ActivoControllerTest` del #33) | Parcial: #109 por integrar; CP-035 espera D-07; CP-036 a CP-038 y CP-053 a CP-056 sin implementar (O-07) |

Requisitos del parcial con al menos una prueba de integración: **11 de 11**, aunque RF-13 solo en lo que ya existe. En el Sprint 2 eran 8 de 9. En la matriz de trazabilidad (PR #105), **42 de los 52 escenarios del parcial** tienen su prueba automatizada:

- **RF-01 a RF-11:** 35 de 36. Falta "Ticket con un activo dado de baja": la regla ya quedó definida en el PR #112 de Ulises (CP-058: 409 sin guardar nada), que QA verificó por la API; se cuenta cuando se integre.
- **RF-13:** 7 de 16. Falta la etiqueta duplicada (D-07) y 8 escenarios de edición, baja y búsqueda, que no están implementados (O-07).

### 7.1 Criterios de aceptación del Release v0.5.0 (plan, sección 6.3)

| Criterio | Estado |
| :--- | :--- |
| 100 % de los casos de prioridad M ejecutados y aprobados | No se cumple: de RF-13 fallan CP-035 (D-07) y no se pueden ejecutar CP-036 a CP-038 ni CP-053 a CP-056, porque la edición, la baja y la búsqueda no existen (O-07) |
| Cobertura ≥ 60 % | Se cumple: 96.7 % |
| Cero defectos críticos abiertos | Se cumple: el único abierto, D-06, es de severidad alta |
| `docker compose up` levanta app, BD y Mailpit en una máquina limpia | Pendiente: CP-046, después de corregir D-06 |

### 7.2 Ejecución de los casos de prueba del Sprint 3

Resultado de los casos del plan que se ejecutaron por primera vez en este sprint (29/11/2026). Los CP-001 a CP-025, CP-049 y CP-050 se ejecutaron en el Sprint 2 y siguen en verde en la corrida de referencia.

| Caso | Qué verifica | Resultado esperado | Resultado obtenido | Estado | Prueba automatizada |
| :--- | :--- | :--- | :--- | :--- | :--- |
| CP-026 | Fecha límite por prioridad | creadoEn + 4, 24, 48 o 72 h | Igual en la respuesta y en la base | Aprobado | `SlaIntegracionTest`, `CalculadoraSlaTest` |
| CP-027 | Cambio de prioridad | Se recalcula desde la creación; solo ADMIN | Recalcula; USUARIO y TECNICO reciben 403 | Aprobado | `SlaIntegracionTest`, `TicketServicePrioridadTest` |
| CP-028 | Plazo leído de `politica_sla` | Usa el valor de la tabla | 10.5 h tras cambiar la tabla | Aprobado | `SlaIntegracionTest` |
| CP-029 | Vencido | Vencido un segundo después del límite | No en el segundo exacto; sí un segundo después | Aprobado | `SlaIntegracionTest`, `RevisorSlaJobTest` |
| CP-030 | Terminados no vencen | RESUELTO, CERRADO y CANCELADO no se marcan | No se marcan | Aprobado | `SlaIntegracionTest` |
| CP-031 | En riesgo | Al 80 % exacto | No a 79.99 %; sí al 80 % | Aprobado | `SlaIntegracionTest`, `CalculadoraSlaTest` |
| CP-032 | Revisor de SLA | Marca en la base, es idempotente y el filtro `vencido` lo encuentra | Así; `@Version` sin cambio en la segunda corrida | Aprobado | `SlaIntegracionTest` |
| CP-033 | Fechas en UTC | ISO-8601 con `Z`, sin desfase | Sin desfase de 6 h | Aprobado | `SlaIntegracionTest` |
| CP-034 | Alta de activo | 201 con `Location`, estado ACTIVO | Así; el estado no se puede elegir | Aprobado | `InventarioIntegracionTest`, `ActivoControllerTest` |
| CP-035 | Etiqueta duplicada | 409 con ProblemDetail | **500** sin ProblemDetail | **Fallido (D-07)** | `InventarioIntegracionTest` (desactivada) |
| CP-036 | Edición de activo | 200 | — | No ejecutable: sin implementar (O-07) | — |
| CP-037 | Baja lógica | Estado BAJA | — | No ejecutable: sin implementar (O-07) | — |
| CP-038 | Búsqueda por etiqueta o serie | Solo los que coinciden | El filtro se ignora | No ejecutable: sin implementar (O-07) | — |
| CP-039 | TECNICO en el inventario | Consulta sí; alta no (403) | Así | Aprobado | `InventarioIntegracionTest` |
| CP-040 | Ticket ligado a un activo | Se guarda el `activoId` | Así | Aprobado | `InventarioIntegracionTest`, `TicketIntegracionTest` |
| CP-041 | Sin token | 401 en los 14 endpoints protegidos | Así; registro y login funcionan sin token | Aprobado | `ProteccionEndpointsIntegracionTest` |
| CP-042 | Rol sin permiso | 403; el rol correcto sí entra | Así en los 14 endpoints | Aprobado | `ProteccionEndpointsIntegracionTest` |
| CP-043 | Formato de error | `application/problem+json` | Así en 401, 403, 404 y 409 | Aprobado | `ProteccionEndpointsIntegracionTest` |
| CP-046 | `docker compose up` en una máquina limpia | App, BD y Mailpit levantan | — | Bloqueado (D-06) | — |
| CP-051 | Alta con datos inválidos | 400 con el campo; no guarda | Así | Aprobado | `InventarioIntegracionTest` |
| CP-052 | Responsable inexistente | 404; no guarda | Así | Aprobado | `InventarioIntegracionTest` |
| CP-053 a CP-056 | Baja por edición, baja de un inexistente, listado sin bajas y búsqueda sin resultados | Según el plan | — | No ejecutable: sin implementar (O-07) | — |
| CP-057 | Detalle de activo inexistente | 404 con ProblemDetail | Así | Aprobado | `InventarioIntegracionTest` |
| CP-058 | Ticket sobre un activo dado de baja | 409; no guarda | 409 con ProblemDetail y 0 tickets guardados (verificado por QA sobre el #112) | Aprobado en revisión | `TicketServiceTest` (#112) |

Resumen: 18 casos aprobados (uno de ellos, CP-058, en un PR en revisión), 1 fallido (CP-035), 1 bloqueado (CP-046) y 7 no ejecutables porque la funcionalidad no existe (CP-036 a CP-038 y CP-053 a CP-056).

---

## 8. Riesgos y bloqueos

| Riesgo / bloqueo | Prob. | Impacto | Mitigación | Responsable |
| :--- | :--- | :--- | :--- | :--- |
| RF-13 incompleto a días del Release v0.5.0 (O-07): sin edición, baja y búsqueda no se cumple el primer criterio de la sección 7.1 | Alta | Alto | Decidir en la review si se completa antes de la etiqueta v0.5.0 o si se registra como alcance pendiente del parcial; QA tiene los casos listos | Melissa / Fernando |
| D-07: un error 500 visible en la demo si se repite una etiqueta | Media | Medio | Manejar la violación de unicidad como 409 con ProblemDetail y activar la prueba `cp035` | Melissa / Ulises (esquema) |
| D-06: la prueba de clonado del checklist falla siguiendo el README | Alta | Alto | Acción B-07 (sigue abierta) | Yahir / Brenda |
| PR de QA esperando revisión; si no entran antes del release, las pruebas del SLA, del inventario y de seguridad no quedan en `main` | Media | Alto | Revisores asignados; integrar #99, #100, #102, #104 y #109, y al final #105 | Fernando (integra) / revisores |
| Dos matrices de trazabilidad distintas: el Excel de `docs/requisitos` y un Word nuevo en el PR #63, con datos que no coinciden con el código | Media | Medio | Acción C-04 | Melissa / Brenda |
| Decisiones de producto abiertas (O-01, O-02) | Media | Medio | Arrastre de B-04 | Fernando / Melissa |

---

## 9. Observaciones de QA sobre el proceso

1. **Cuello de botella en las revisiones.** Al corte, 8 de los PR abiertos son de QA y están en verde, sin conflictos y con revisor asignado. Como Yahir no puede integrar por ahora, Fernando integra todo. Se recomienda que cada revisor apruebe en las 24 horas siguientes a la asignación, sobre todo antes del release.
2. **Títulos de PR fuera del formato.** Los PR #89 y #90 (`feat: ...`) se integraron sin la referencia a la historia, y el #87 y el #59 con el formato del nombre de la rama (`Ci/tid 27 ...`). El manual pide `tipo(TID-XX): descripción`, porque así se evalúa la contribución individual.
3. **PR sin descripción y alcance sin verificar.** El PR #63 se abrió sin la plantilla del manual, y su título no coincide con lo que contiene. Su matriz marcaba RF-13 y RF-14 como completados, y el #33 se integró sin la edición, la baja ni la búsqueda. QA y Sashid dejaron la revisión del #63 con los puntos a corregir. La Definición de Terminado pide cumplir los criterios de aceptación de la historia antes de integrar.
4. **Defectos sembrados en la revisión.** Se mantuvo la práctica del Sprint 2: antes de abrir cada PR de pruebas, se comprobó que fallaran si se mete un error (sección 4.3).

---

## 10. Seguimiento de las acciones del Sprint 2

| ID | Acción | Estado | Evidencia |
| :--- | :--- | :--- | :--- |
| B-01 | Quitar de JaCoCo las exclusiones de `Ticket`, `HistorialEstado`, `Comentario` y `PoliticaSla` | Cumplida, en revisión | PR #104: quita también la de `Activo`; gate en 96.3 % solo con ese cambio |
| B-02 | Abrir cada defecto u observación como issue en cuanto se detecte | Cumplida | O-05 (#101) y O-06 (#103) el mismo día; D-07 y O-07 se registran al detectarse |
| B-03 | No encadenar PR | Cumplida por QA | Los 5 PR del sprint salen de `main`; el #105 solo se integra después, sin depender de otra rama |
| B-04 | Resolver O-01 y O-02 antes de la review del Sprint 2 | No cumplida | Los issues #78 y #79 siguen abiertos |
| B-05 | Integrar RF-13 (PR #33) y automatizar sus pruebas | Parcial | El #33 entró el 29/11 y QA automatizó sus pruebas el mismo día (#109), pero RF-13 está incompleto (O-07) |
| B-06 | Cada módulo nuevo llega con sus pruebas unitarias | Cumplida | SLA: `CalculadoraSlaTest`, `RevisorSlaJobTest` y `TicketServicePrioridadTest` (35 pruebas); inventario: `ActivoServiceTest` (5) |
| B-07 | Agregar el paso del `.env` al README (D-06) y cerrarlo con la prueba de clonado | No cumplida | Issue #96 abierto |

---

## 11. Acciones de mejora para el Sprint 4

| ID | Acción | Responsable | Origen |
| :--- | :--- | :--- | :--- |
| C-01 | Revisar e integrar los PR de QA antes de la etiqueta v0.5.0: #99, #100, #102, #104 y #109, y al final #105 | Revisores asignados (Fernando, Ulises, Sashid, Yahir y Melissa); integra Fernando | Sección 9, observación 1 |
| C-02 | Completar RF-13 (edición, baja lógica y búsqueda) y corregir D-07; QA automatiza CP-036 a CP-038 y CP-053 a CP-056 y activa `cp035`. Confirmar la regla del activo dado de baja (CP-058) | Melissa / Ulises / Brenda | Secciones 6 y 7.1 |
| C-03 | Corregir D-06 y ejecutar la prueba de clonado (CP-046) | Yahir / Brenda | Sección 7.1 |
| C-04 | Una sola matriz de trazabilidad: el Excel de `docs/requisitos`, alineada con el código | Melissa / Brenda | Sección 8 |
| C-05 | Decidir O-05 (precisión de fechas) y O-06 (`@PreAuthorize` en tickets y comentarios) | Ulises / Sashid | Sección 6 |
| C-06 | Títulos de PR con el formato `tipo(TID-XX): descripción` | Todo el equipo; vigila Brenda en las revisiones | Sección 9, observación 2 |
| C-07 | Resolver O-01 y O-02 (arrastre de B-04) | Fernando / Melissa | Sección 10 |
| C-08 | Recuperar la base de la pirámide: las notificaciones y los indicadores llegan con pruebas unitarias, y QA usa `@WebMvcTest` cuando no hace falta la base real | Brenda / Fernando / Yahir | Sección 4.1 |

---

## 12. Entregables de QA del sprint

| Entregable | Referencia | Estado |
| :--- | :--- | :--- |
| Pruebas de integración del SLA (RF-10 y RF-11) | TID-36, PR #99 | Integrado el 04/12 |
| Prueba de punta a punta del ciclo de vida del ticket | TID-37, PR #100 | Integrado el 05/12 |
| Verificación del 100 % de los endpoints protegidos | TID-38, PR #102 | Integrado el 29/11 |
| Pruebas de integración del inventario de activos (RF-13) | TID-42, PR #109 | Integrado el 04/12 |
| Cobertura sin las exclusiones de entidades (acción B-01) | TID-39, PR #104 | Integrado el 30/11 |
| Matriz de trazabilidad: pruebas automatizadas del parcial | TID-40, PR #105 | Integrado el 04/12 |
| Reporte de calidad del Sprint 2 (arrastre) | TID-20, PR #95 | Integrado el 04/12 |
| Verificación de entorno v0.6 (arrastre) | TID-13, PR #97 | Integrado el 30/11 |
| Plan de pruebas v1.1.3 (arrastre) | TID-15, PR #98 | Integrado el 04/12 |
| Issues O-05 y O-06 | #101 y #103 | Registrados |
| Issues D-07 y O-07 | #106 y #107 | Registrados |
| Revisión de QA del PR #63 (manual de usuario y matriz) | PR #63 | Dos rondas: cambios solicitados |
| Revisión de QA del PR #111 (O-05, fechas en microsegundos) | PR #111 | Integrado el 05/12, con el registro de usuario corregido |
| Revisión de QA del PR #112 (CP-058, activo dado de baja) | PR #112 | Integrado el 04/12; verificado por la API |
| Ajustes de la revisión de Ulises a la prueba de punta a punta | TID-49, PR #127 | Integrado el 06/12 |
| Prueba de clonado en una máquina limpia (CP-046) | — | Bloqueada por D-06 |
| Reporte de calidad del Sprint 3 | TID-41, este documento | Integrado (v0.9.1 en el PR #108); v1.0 con este cierre |

---

## 13. Historial del documento

| Versión | Fecha | Autor | Cambio |
| :--- | :--- | :--- | :--- |
| 0.9 | 29/11/2026 | Brenda | Corte previo a la review del Sprint 3, ya con el inventario (#33) en `main`: objetivos, gates, pruebas, defectos sembrados, cobertura sin exclusiones, D-07, observaciones O-05 a O-07, trazabilidad, criterios del Release v0.5.0, riesgos y acciones. Pendiente de cerrar cuando se integren los PR de QA |
| 0.9.1 | 29/11/2026 | Brenda | #102 integrado; números de los PR (#108, #109) e issues (#106, #107); decisiones de la PO sobre O-07 y D-07; revisiones de QA del #63, #111 y #112; nueva sección 7.2 con la ejecución de cada caso del sprint |
| 1.0 | 06/12/2026 | Brenda | Cierre del reporte: los PR de QA del sprint (#95, #97, #98, #99, #100, #102, #104, #105, #108, #109) y las correcciones de ellos (#111, #112, #127) están integrados en `main`. Siguen abiertos D-06 (#96), D-07 (#106, corrección en el PR #123) y O-07 (#107) |
