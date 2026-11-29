# TI-Desk · Reporte de calidad del Sprint 3

- **Documento:** Reporte de calidad del Sprint 3 (semanas 7–8, Release v0.5.0)
- **Responsable:** Brenda Nashelly Gómez Reyes, QA
- **Respaldo:** Yahir Antonio Bautista Ramirez, DevOps / SRE
- **Referencia:** Plan de pruebas v1.1.3, secciones 5, 6.3, 8 y 9; documento de tareas por integrante (Sprint 3)
- **Corte de datos:** 29/11/2026. `main` en el commit `a84868e`, más los PR de QA del sprint (#99, #100, #102 y #104) combinados para la ejecución de referencia
- **Fecha de elaboración:** 29/11/2026
- **Estado:** corte previo a la review del Sprint 3. Se cierra (v1.0) cuando se integren los PR de QA y el inventario (PR #33).
- **Evidencia:** [salida de `mvnw verify`](evidencias/sprint3-mvn-verify.txt) y los PR #99, #100, #102, #104 y #105

---

## 1. Resumen ejecutivo

- El cálculo del SLA entró a `main` (RF-10 con el PR #89 y RF-11 con el PR #90, de Fernando), junto con la semilla de datos y los respaldos para la demo (PR #91 y #94, de Ulises).
- QA completó **todas sus tareas del Sprint 3 que no dependen de otro módulo**: pruebas de integración del SLA, prueba de punta a punta, verificación del 100 % de los endpoints protegidos, cobertura sin las exclusiones de entidades y la parte de QA de la matriz de trazabilidad. Están en 5 PR en revisión (sección 12).
- Con esos PR, la suite pasa **420 de 420 pruebas** (185 unitarias, 75 de rebanada y 160 de integración con Testcontainers) en `BUILD SUCCESS`. Al cierre del Sprint 2 eran 313.
- La cobertura de líneas del gate es de **96.7 %** (umbral: 60 %) **ya contando** las entidades `Ticket`, `HistorialEstado`, `Comentario` y `PoliticaSla`, que antes se excluían. La capa de servicio está en **99.1 %**.
- QG-3 sigue en 0: SpotBugs sin hallazgos y Checkstyle sin violaciones.
- No se encontraron defectos nuevos. Se registraron **2 observaciones** como issues en cuanto se detectaron (O-05 y O-06). Sigue abierto el **D-06** (falta el paso del `.env` en el README).
- **Bloqueado:** el inventario de activos (RF-13, PR #33) sigue sin integrarse, y con él sus pruebas y la prueba de clonado (CP-046), que espera la corrección de D-06.

---

## 2. Objetivos de QA del sprint

| Objetivo (documento de tareas, Sprint 3) | Estado | Evidencia |
| :--- | :--- | :--- |
| Prueba de integración de punta a punta: registro, login, crear ticket, asignar, cambiar estado y verificar historial | Hecho, en revisión | PR #100 (TID-37): 2 pruebas, todo por la API real |
| Pruebas de SLA: fecha límite por prioridad, recálculo al cambiar la prioridad y el job de vencidos | Hecho, en revisión | PR #99 (TID-36): 21 pruebas, CP-026 a CP-033 |
| Confirmar que el 100 % de los endpoints esté protegido (con Sashi) | Hecho, en revisión | PR #102 (TID-38): 45 pruebas sobre los 11 endpoints; revisor Sashid |
| Cobertura ≥ 60 % | Hecho, en revisión | 96.7 % sin las exclusiones de entidades; PR #104 (TID-39) |
| Completar con Melisa la parte del parcial de la matriz de trazabilidad | Hecho, en revisión | PR #105 (TID-40): 35 de 36 escenarios de RF-01 a RF-11 con prueba automatizada |
| Ejecutar la prueba de `docker compose up` en una máquina limpia (CP-046) | Bloqueado | Espera la corrección de D-06 (issue #96) |
| Entregar el reporte de calidad del sprint | Hecho | Este documento |

Arrastre del Sprint 2, también entregado en este periodo: reporte de calidad del Sprint 2 (PR #95, aprobado), verificación de entorno v0.6 con los 6 integrantes en todos los criterios (PR #97) y plan de pruebas v1.1.3 (PR #98).

---

## 3. Quality gates

| # | Gate | Umbral | Estado al 29/11/2026 |
| :--- | :--- | :--- | :--- |
| QG-1 | Compilación y pruebas | 100 % en verde | Activo en CI. 352 de 352 en `main`; 420 de 420 con los PR de QA |
| QG-2 | Cobertura de líneas (JaCoCo) | ≥ 60 % parcial; ≥ 80 % en servicios (final) | Activo: 96.7 % en el gate y 99.1 % en servicios. Con el PR #104 solo queda excluida `Activo` (sección 5) |
| QG-3 | Análisis estático | Sin bloqueantes ni críticos | Activo desde el PR #43: SpotBugs y Checkstyle rompen el build; 0 hallazgos |
| QG-4 | Dependencias e imagen | Sin vulnerabilidades críticas ni altas | En curso: Dependabot activo (PR #66, #67, #84 y #85 integrados); Trivy en el Sprint 4 |
| QG-5 | Revisión de código | ≥ 1 aprobación de otro integrante | Activo. Ver las observaciones 1 y 3 de la sección 9 |

---

## 4. Pruebas

Ejecución de referencia: `./mvnw -B clean verify` el 29/11/2026, con Testcontainers y `postgres:16`, sobre `main` (`a84868e`) con los PR #99, #100, #102 y #104 combinados. Resultado: 420 de 420, `BUILD SUCCESS` en 1 min 59 s, todas las reglas de cobertura cumplidas, 0 hallazgos de SpotBugs y 0 violaciones de Checkstyle. Cada uno de esos PR también pasa solo sobre `main` (373, 354, 397 y 352 pruebas). La salida está en [`evidencias/sprint3-mvn-verify.txt`](evidencias/sprint3-mvn-verify.txt).

### 4.1 Por nivel de la pirámide

| Nivel | Clases | Pruebas | Proporción | Tiempo |
| :--- | ---: | ---: | ---: | ---: |
| Unitarias (JUnit 5 + Mockito) | 17 | 185 | 44 % | ≈ 3 s |
| Rebanada (`@WebMvcTest`) | 6 | 75 | 18 % | ≈ 3 s |
| Integración (`@SpringBootTest` + Testcontainers) | 12 | 160 | 38 % | ≈ 60 s |
| **Total** | **35** | **420** | Fallas: 0 | |

| Métrica | Valor | Meta del plan |
| :--- | :--- | :--- |
| Pruebas que pasan | 420 de 420 | 100 % |
| Proporción de unitarias | 44 % (62 % si se suman las de rebanada) | ≥ 70 % |
| Suite unitaria | ≈ 3 s | < 10 s |
| Pruebas nuevas desde el Sprint 2 | 107 (de 313 a 420): 35 unitarias del SLA (Fernando), 68 de integración (QA) y 4 de la semilla (Ulises) | — |

**Evaluación de QA:** la proporción de unitarias bajó del 48 % al 44 %, porque las tareas de QA de este sprint son de integración por definición (plan, sección 3: la integración se concentra en los Sprints 2 y 3). Lo importante es que el módulo nuevo del sprint, el SLA, llegó con sus pruebas unitarias (35), como pedía la acción B-06. La pirámide sigue teniendo forma correcta si se cuentan las de rebanada (62 % frente a 38 %). En los Sprints 4 a 6 la proporción debe subir: los módulos que faltan (inventario, notificaciones e indicadores) deben llegar con sus unitarias.

### 4.2 Pruebas de integración nuevas del sprint

| Clase | Requisito / caso | Pruebas | PR |
| :--- | :--- | ---: | :--- |
| `SlaIntegracionTest` | RF-10, RF-11 (CP-026 a CP-033) | 21 | #99 |
| `FlujoCompletoIntegracionTest` | Punta a punta, RF-01 a RF-08 y RF-10 | 2 | #100 |
| `ProteccionEndpointsIntegracionTest` | CP-041 a CP-043 en los 11 endpoints | 45 | #102 |

Casos que solo se pueden comprobar en integración y que ya están automatizados:

- **CP-028:** si se cambia `politica_sla` en la base, el siguiente ticket usa el valor nuevo (10.5 h en lugar de 24 h). Confirma que el plazo no está fijo en el código.
- **CP-029, CP-031 y CP-032:** con un `Clock` fijo y la base real, el revisor marca vencido un segundo después del límite (no en el segundo exacto), en riesgo al 80 % exacto (no un segundo antes) y no vuelve a guardar un ticket que no cambió (`@Version` igual en la segunda corrida). No hace falta esperar 5 minutos.
- **Punta a punta:** el ADMIN convierte a un usuario recién registrado en técnico por la API, y el historial final registra 7 cambios con el autor correcto de cada uno (solicitante, técnico o ADMIN).
- **Inventario de endpoints:** la prueba compara su lista con los endpoints que Spring registra al arrancar. Si alguien agrega un endpoint sin incluirlo en la prueba, el build falla. Cuando entre RF-13, la prueba obligará a cubrir los endpoints de activos.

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
| Gate de JaCoCo (sin las exclusiones de entidades, PR #104) | 96.7 % (695 de 719) | 91.7 % (199 de 217) |
| Reporte global, sin exclusiones | 93.4 % (767 de 821) | 90.7 % (215 de 237) |
| Capa de servicio (5 clases `*Service`) | 99.1 % (225 de 227) | 92.8 % (116 de 125) |

| Clase | Líneas | Ramas |
| :--- | :--- | :--- |
| `TicketService` | 100 % | 92.9 % |
| `ComentarioService` | 100 % | 100 % |
| `UsuarioService` | 100 % | 87.5 % |
| `AuthService` | 100 % | 100 % |
| `JwtService` | 92.6 % | 75.0 % |
| `CalculadoraSla` (nueva) | 100 % | 100 % |
| `RevisorSlaJob` (nueva) | 81.6 % | 85.7 % |

**Evaluación de QA:** se cumplió la acción B-01. Las entidades `Ticket` (96.6 %), `HistorialEstado` (87.5 %), `Comentario` (100 %) y `PoliticaSla` (80 %) ya cuentan para el gate, y aun así la cobertura queda muy arriba del umbral. Solo queda excluida `Activo` (15.6 %), hasta que entre RF-13. Lo que no cubre `RevisorSlaJob` es el registro en el log; su lógica está cubierta.

---

## 6. Defectos y observaciones

**Defectos (`bug`):** ninguno nuevo en el sprint. Sigue abierto 1 del Sprint 2.

| ID | Defecto | Severidad | Estado |
| :--- | :--- | :--- | :--- |
| D-06 | Siguiendo el README, la aplicación no arranca: falta el paso de crear el `.env` con `JWT_SECRET`, `ADMIN_EMAIL` y `ADMIN_PASSWORD` (issue #96) | Alta | Abierto (Yahir). Bloquea la prueba de clonado (CP-046) |

**Observaciones nuevas (registradas como issue en cuanto se detectaron, acción B-02):**

| ID | Observación | Impacto | Decide | Estado |
| :--- | :--- | :--- | :--- | :--- |
| O-05 | `POST /tickets` responde `creadoEn` y `fechaLimiteSla` con nanosegundos, pero PostgreSQL los guarda con microsegundos y redondea; un `GET` posterior devuelve un valor distinto en menos de 1 µs (issue #101) | Bajo: no afecta el SLA; un cliente que compare las fechas verá que no coinciden | Ulises | Abierta. Sugerencia: truncar a microsegundos al tomar la hora |
| O-06 | `TicketController` y `ComentarioController` no usan `@PreAuthorize`, aunque el CONTRIBUTING lo pide en todo endpoint; la autorización por rol está en los servicios (issue #103) | Bajo: no hay hueco de seguridad (la prueba de TID-38 lo confirma); es de consistencia | Sashid | Abierta |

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
| RF-13 Inventario de activos | CP-034 a CP-039 y CP-051 a CP-057 | — | Bloqueado: PR #33 |

Requisitos del parcial con al menos una prueba de integración: **10 de 11** (RF-01 a RF-08, RF-10 y RF-11); falta RF-13. En el Sprint 2 eran 8 de 9. En la matriz de trazabilidad (PR #105), 35 de los 36 escenarios de RF-01 a RF-11 tienen su prueba automatizada; el que falta es "Ticket con un activo dado de baja", cuya regla siguen sin confirmar Ulises y Melissa.

### 7.1 Criterios de aceptación del Release v0.5.0 (plan, sección 6.3)

| Criterio | Estado |
| :--- | :--- |
| 100 % de los casos de prioridad M ejecutados y aprobados | No se cumple todavía: faltan los 13 casos de RF-13 (CP-034 a CP-039 y CP-051 a CP-057) |
| Cobertura ≥ 60 % | Se cumple: 96.7 % |
| Cero defectos críticos abiertos | Se cumple: el único abierto, D-06, es de severidad alta |
| `docker compose up` levanta app, BD y Mailpit en una máquina limpia | Pendiente: CP-046, después de corregir D-06 |

---

## 8. Riesgos y bloqueos

| Riesgo / bloqueo | Prob. | Impacto | Mitigación | Responsable |
| :--- | :--- | :--- | :--- | :--- |
| RF-13 sin integrar a días del Release v0.5.0: sin él no se cumple el primer criterio de la sección 7.1 | Alta | Alto | Atender la revisión de Sashid, integrar el #33 y que QA automatice sus 13 casos en el mismo día | Melissa / Sashid / Brenda |
| D-06: la prueba de clonado del checklist falla siguiendo el README | Alta | Alto | Acción B-07 (sigue abierta) | Yahir / Brenda |
| 8 PR de QA esperando revisión; si no entran antes del release, las pruebas del SLA y de seguridad no quedan en `main` | Media | Alto | Asignar revisores (ya asignados) e integrar en orden: #99, #100, #102 y #104, y al final #105 | Fernando (integra) / revisores |
| Dos matrices de trazabilidad distintas: el Excel de `docs/requisitos` y un Word nuevo en el PR #63, con datos que no coinciden con el código | Media | Medio | Acción C-04 | Melissa / Brenda |
| Decisiones de producto abiertas (O-01, O-02) | Media | Medio | Arrastre de B-04 | Fernando / Melissa |

---

## 9. Observaciones de QA sobre el proceso

1. **Cuello de botella en las revisiones.** Al corte hay 12 PR abiertos; 8 son de QA y están en verde, sin conflictos y con revisor asignado. Como Yahir no puede integrar por ahora, Fernando integra todo. Se recomienda que cada revisor apruebe en las 24 horas siguientes a la asignación, sobre todo antes del release.
2. **Títulos de PR fuera del formato.** Los PR #89 y #90 (`feat: ...`) se integraron sin la referencia a la historia, y el #87 y el #59 con el formato del nombre de la rama (`Ci/tid 27 ...`). El manual pide `tipo(TID-XX): descripción`, porque así se evalúa la contribución individual.
3. **PR sin descripción.** El PR #63 se abrió sin la plantilla del manual, y su título no coincide con lo que contiene. QA dejó la revisión con los puntos a corregir (sección 12).
4. **Defectos sembrados en la revisión.** Se mantuvo la práctica del Sprint 2: antes de abrir cada PR de pruebas, se comprobó que fallaran si se mete un error (sección 4.3).

---

## 10. Seguimiento de las acciones del Sprint 2

| ID | Acción | Estado | Evidencia |
| :--- | :--- | :--- | :--- |
| B-01 | Quitar de JaCoCo las exclusiones de `Ticket`, `HistorialEstado`, `Comentario` y `PoliticaSla` | Cumplida, en revisión | PR #104; gate en 96.5 % solo con ese cambio |
| B-02 | Abrir cada defecto u observación como issue en cuanto se detecte | Cumplida | O-05 (#101) y O-06 (#103), registradas el mismo día |
| B-03 | No encadenar PR | Cumplida por QA | Los 5 PR del sprint salen de `main`; el #105 solo se integra después, sin depender de otra rama |
| B-04 | Resolver O-01 y O-02 antes de la review del Sprint 2 | No cumplida | Los issues #78 y #79 siguen abiertos |
| B-05 | Integrar RF-13 (PR #33) y automatizar sus pruebas | No cumplida | El PR #33 sigue abierto |
| B-06 | Cada módulo nuevo llega con sus pruebas unitarias | Cumplida para el SLA | `CalculadoraSlaTest`, `RevisorSlaJobTest` y `TicketServicePrioridadTest` (35 pruebas); `ActivoServiceTest` espera al #33 |
| B-07 | Agregar el paso del `.env` al README (D-06) y cerrarlo con la prueba de clonado | No cumplida | Issue #96 abierto |

---

## 11. Acciones de mejora para el Sprint 4

| ID | Acción | Responsable | Origen |
| :--- | :--- | :--- | :--- |
| C-01 | Revisar e integrar los PR de QA antes de la etiqueta v0.5.0: #99, #100, #102 y #104, y al final #105 | Revisores asignados (Fernando, Ulises, Sashid, Yahir y Melissa); integra Fernando | Sección 9, observación 1 |
| C-02 | Integrar RF-13 (PR #33) y automatizar CP-034 a CP-039 y CP-051 a CP-057; confirmar la regla del activo dado de baja (CP-058) | Melissa / Ulises / Brenda | Sección 7.1 |
| C-03 | Corregir D-06 y ejecutar la prueba de clonado (CP-046) | Yahir / Brenda | Sección 7.1 |
| C-04 | Una sola matriz de trazabilidad: el Excel de `docs/requisitos`, alineada con el código | Melissa / Brenda | Sección 8 |
| C-05 | Decidir O-05 (precisión de fechas) y O-06 (`@PreAuthorize` en tickets y comentarios) | Ulises / Sashid | Sección 6 |
| C-06 | Títulos de PR con el formato `tipo(TID-XX): descripción` | Todo el equipo; vigila Brenda en las revisiones | Sección 9, observación 2 |
| C-07 | Resolver O-01 y O-02 (arrastre de B-04) | Fernando / Melissa | Sección 10 |

---

## 12. Entregables de QA del sprint

| Entregable | Referencia | Estado |
| :--- | :--- | :--- |
| Pruebas de integración del SLA (RF-10 y RF-11) | TID-36, PR #99 | En revisión (Fernando) |
| Prueba de punta a punta del ciclo de vida del ticket | TID-37, PR #100 | En revisión (Ulises) |
| Verificación del 100 % de los endpoints protegidos | TID-38, PR #102 | En revisión (Sashid) |
| Cobertura sin las exclusiones de entidades (acción B-01) | TID-39, PR #104 | En revisión (Yahir) |
| Matriz de trazabilidad: pruebas automatizadas de RF-01 a RF-11 | TID-40, PR #105 | En revisión (Melissa) |
| Reporte de calidad del Sprint 2 (arrastre) | TID-20, PR #95 | Aprobado por Melissa; falta integrar |
| Verificación de entorno v0.6 (arrastre) | TID-13, PR #97 | En revisión (Yahir) |
| Plan de pruebas v1.1.3 (arrastre) | TID-15, PR #98 | En revisión (Yahir) |
| Issues O-05 y O-06 | #101 y #103 | Registrados |
| Revisión de QA del PR #63 (manual de usuario y matriz) | PR #63 | Hecha: cambios solicitados |
| Prueba de clonado en una máquina limpia (CP-046) | — | Bloqueada por D-06 |
| Pruebas del inventario de activos (RF-13) | — | Bloqueadas por el PR #33 |
| Reporte de calidad del Sprint 3 | TID-41, este documento | En PR |

---

## 13. Historial del documento

| Versión | Fecha | Autor | Cambio |
| :--- | :--- | :--- | :--- |
| 0.9 | 29/11/2026 | Brenda | Corte previo a la review del Sprint 3: objetivos, gates, pruebas, defectos sembrados, cobertura sin exclusiones, observaciones O-05 y O-06, trazabilidad, criterios del Release v0.5.0, riesgos y acciones. Pendiente de cerrar cuando se integren los PR de QA y el #33 |
