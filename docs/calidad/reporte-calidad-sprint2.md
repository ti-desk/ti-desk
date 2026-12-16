# TI-Desk · Reporte de calidad del Sprint 2

- **Documento:** Reporte de calidad del Sprint 2 (semanas 5–6)
- **Responsable:** Brenda Nashelly Gómez Reyes, QA
- **Respaldo:** Yahir Antonio Bautista Ramirez, DevOps / SRE
- **Referencia:** Plan de pruebas v1.1.2, secciones 5, 8 y 9; Minuta del Sprint Planning #2 (16/11/2026)
- **Corte de datos:** cierre del Sprint 2, rama `main` en el commit `7ac2df3` (PR #73, integrado el 22/11/2026)
- **Fecha de elaboración:** 22/11/2026; actualizado al cierre el 28/11/2026
- **Estado:** versión final del Sprint 2. Los cambios posteriores al cierre están en la sección 13.
- **Evidencia:** [registro de ejecución de los 57 casos](ejecucion-casos-de-prueba.md), [salida de `mvnw verify`](evidencias/sprint2-mvn-verify.txt) y capturas de JaCoCo en [`assets/capturas/calidad/`](../../assets/capturas/calidad/)

---

## 1. Resumen ejecutivo

- El flujo del ticket del Sprint 2 está en `main`: asignación con bloqueo optimista (RF-06, PR #70), comentarios con visibilidad por rol (RF-07, PR #71), máquina de estados con historial (RF-08, PR #69) y detalle del ticket. También entraron el registro, el login y la administración de usuarios del arrastre del Sprint 1 (PR #45, #55 y #61).
- La suite pasa **313 de 313 pruebas** (150 unitarias, 75 de rebanada y 88 de integración con Testcontainers) en `BUILD SUCCESS`. En el Sprint 1 eran 16.
- La cobertura de líneas que mide el gate es de **97.9 %** (umbral: 60 %), y la de la capa de servicio, de **98.6 %**. A diferencia del Sprint 1, el valor ya es representativo: mide servicios, controladores y seguridad con reglas de negocio reales.
- QG-3 (análisis estático) ya está integrado al build: SpotBugs reporta 0 hallazgos y Checkstyle, 0 violaciones (PR #43).
- Se encontraron y corrigieron **5 defectos** antes de llegar a `main` o en cuanto se detectaron; dos de ellos solo se ven en pruebas de integración o de concurrencia (sección 6). Quedan **4 observaciones abiertas** que dependen de decisiones de producto.
- En la verificación de cierre (23/11) se encontró el **D-06**: siguiendo el README, la aplicación no arranca porque falta el paso del archivo `.env` (sección 6).
- **Bloqueado:** las pruebas del inventario de activos (RF-13) dependen del PR #33 de Melissa, con cambios solicitados desde el 17/11 y conflictos con `main`.

---

## 2. Objetivos de QA del sprint

| Objetivo (Minuta del Planning #2 y documento de tareas) | Estado | Evidencia |
| :--- | :--- | :--- |
| Pruebas de integración y de API de asignación, comentarios, máquina de estados e historial | Hecho | PR #73 (integrado el 22/11): 35 pruebas (CP-016 a CP-025 y CP-050) |
| Cubrir cada transición permitida y cada no permitida (409) | Hecho | PR #73: flujo completo con reapertura y cierre; 409 con la regla; estados finales sin salida |
| Visibilidad por rol: USUARIO solo lo suyo, TÉCNICO los sin asignar y los propios, ADMIN todo | Hecho | PR #72 (listado, CP-013 a CP-015) y PR #73 (detalle y comentarios, CP-016, CP-021 y CP-050) |
| Bloqueo optimista con dos asignaciones simultáneas | Hecho | PR #73: 4 técnicos a la vez, repetido 5 veces (CP-019) |
| Pruebas del inventario de activos | Bloqueado | El PR #33 (RF-13) no está en `main` |
| Revisar en los PR que las pruebas tengan aserciones reales | Hecho | Revisiones de los PR #44, #69, #70 y #71; prueba de mutación en el PR #73 (sección 4.3) |
| Entregar el reporte de calidad del sprint | Hecho | Este documento y el [registro de ejecución de casos](ejecucion-casos-de-prueba.md) |

---

## 3. Quality gates

| # | Gate | Umbral | Estado al cierre (22/11/2026) |
| :--- | :--- | :--- | :--- |
| QG-1 | Compilación y pruebas | 100 % en verde | Activo en CI (`mvn -B verify`); 313 de 313 en la ejecución de referencia |
| QG-2 | Cobertura de líneas (JaCoCo) | ≥ 60 % parcial; ≥ 80 % en servicios (final) | Activo: 97.9 % en el gate; 98.6 % en servicios. Siguen 5 entidades excluidas (sección 5) |
| QG-3 | Análisis estático | Sin bloqueantes ni críticos | **Activo** desde el PR #43: SpotBugs (`effort=Max`, `threshold=Medium`) y Checkstyle rompen el build; 0 hallazgos |
| QG-4 | Dependencias e imagen | Sin vulnerabilidades críticas ni altas | En curso: Dependabot abrió los PR #65 a #68 (Yahir); Trivy planeado para el Sprint 4 |
| QG-5 | Revisión de código | ≥ 1 aprobación de otro integrante | Activo. 15 PR integrados desde el 16/11, todos con PR; ver la observación 1 de la sección 9 |

---

## 4. Pruebas

Ejecución de referencia: `./mvnw clean verify` el 22/11/2026, con Testcontainers y `postgres:16`, sobre la rama del PR #73 al día con `main` (`50eb5c0`). Resultado: `BUILD SUCCESS` en 1 min 48 s, todas las reglas de cobertura cumplidas, SpotBugs con 0 hallazgos y Checkstyle con 0 violaciones.

Verificación de cierre: el 23/11/2026 se repitió `./mvnw -B clean verify` sobre `main` ya con el PR #73 integrado (`7ac2df3`): 313 de 313, `BUILD SUCCESS` en 2 min 18 s, 0 hallazgos de SpotBugs y 0 violaciones de Checkstyle. La salida está en [`evidencias/sprint2-mvn-verify.txt`](evidencias/sprint2-mvn-verify.txt).

### 4.1 Por nivel de la pirámide

| Nivel | Clases | Pruebas | Proporción |
| :--- | ---: | ---: | ---: |
| Unitarias (JUnit 5 + Mockito) | 13 | 150 | 48 % |
| Rebanada (`@WebMvcTest`) | 6 | 75 | 24 % |
| Integración (`@SpringBootTest` + Testcontainers) | 9 | 88 | 28 % |
| **Total** | **28** | **313** | Fallas: 0 |

| Métrica | Valor | Meta del plan |
| :--- | :--- | :--- |
| Pruebas que pasan | 313 de 313 | 100 % |
| Proporción de unitarias | 48 % (72 % si se suman las de rebanada) | ≥ 70 % |
| Suite unitaria | ≈ 4 s | < 10 s |
| Pruebas nuevas desde el Sprint 1 | 297 (de 16 a 313) | — |

**Evaluación de QA:** la proporción de unitarias quedó debajo de la meta del plan porque este sprint se concentró en probar flujos completos (concurrencia, visibilidad por rol y transiciones), que solo se pueden verificar con la base real. La pirámide sigue teniendo forma correcta si se cuentan las de rebanada. Para no invertirla, los módulos que faltan (CalculadoraSla y activos) deben llegar con sus pruebas unitarias (acción B-06).

### 4.2 Pruebas de integración

| Clase | Requisito | Pruebas | Autor | PR |
| :--- | :--- | ---: | :--- | :--- |
| `AutenticacionIntegracionTest` | RF-01, RF-02, seguridad | 14 | Brenda | #53 (y corrección de `cp006` en el #72) |
| `UsuarioAdministracionIntegracionTest` | RF-03 | 11 | Brenda | #64 |
| `TicketIntegracionTest` | RF-04, RF-05 | 13 | Brenda | #72 |
| `TicketFlujoIntegracionTest` | RF-05 (detalle), RF-06, RF-08 | 26 | Brenda | #73 |
| `ComentarioIntegracionTest` | RF-07 | 9 | Brenda | #73 |
| `InfraestructuraTest` | Humo, Flyway | 5 | Brenda | #48 |
| `SemillaDesarrolloTest` | Semilla solo en el perfil `dev` | 2 | Ulises | #44 |
| `TicketSpecificationsTest` | RF-05 (consultas) | 5 | Ulises | #44 |
| `GeneradorFolioTest` | RF-04 (folio) | 3 | Ulises | #44 |

Casos que solo se pueden comprobar en integración y que ya están automatizados:

- **CP-012:** 10 tickets creados al mismo tiempo reciben folios únicos y consecutivos.
- **CP-019:** 4 técnicos toman el mismo ticket a la vez; gana uno solo, los demás reciben 409 y el historial registra una sola asignación.
- **CP-022:** el flujo ABIERTO → ASIGNADO → EN_PROCESO → EN_ESPERA → EN_PROCESO → RESUELTO → EN_PROCESO (reapertura) → RESUELTO → CERRADO deja 9 renglones en el historial, con su estado anterior, autor y motivo.

### 4.3 Comprobación de que las pruebas detectan errores

Para confirmar que las pruebas del PR #73 no pasan "por pasar", el 20/11/2026 metí a propósito dos defectos en el código, sin integrarlos:

1. Regresar la búsqueda con visibilidad en `asignar` (el defecto D-04, ya corregido).
2. Mostrar los comentarios internos a todos los roles.

Resultado: fallaron 4 pruebas (las tres de CP-019 y la de CP-021), como se esperaba. Después regresé el código a como estaba.

---

## 5. Cobertura

| Medición (22/11/2026) | Líneas | Ramas |
| :--- | :--- | :--- |
| Gate de JaCoCo (con las exclusiones de `pom.xml`) | 97.9 % (523 de 534) | 91.5 % (173 de 189) |
| Reporte global, sin exclusiones | 93.3 % (698 de 748) | 90.4 % (189 de 209) |
| Capa de servicio (5 clases `*Service`) | 98.6 % (216 de 219) | 92.6 % (112 de 121) |

![Reporte de JaCoCo al cierre del Sprint 2](../../assets/capturas/calidad/sprint2-jacoco-global.png)

| Servicio | Líneas | Ramas |
| :--- | :--- | :--- |
| `TicketService` | 99.1 % | 92.6 % |
| `ComentarioService` | 100 % | 100 % |
| `UsuarioService` | 100 % | 87.5 % |
| `AuthService` | 100 % | 100 % |
| `JwtService` | 92.6 % | 75.0 % |

Exclusiones del gate en `pom.xml`: `**/config/**`, `**/dto/**`, `**/*Application.class` y 5 entidades JPA: `Ticket`, `HistorialEstado`, `Activo`, `PoliticaSla` y `Comentario`. `Usuario` ya no se excluye.

**Evaluación de QA:** la acción A-02 del Sprint 1 quedó a medias. Las entidades de tickets y comentarios ya tienen lógica probada (`Ticket` 91.5 %, `HistorialEstado` 87.5 %, `Comentario` 100 %, `PoliticaSla` 80 %), así que ya no hay razón para excluirlas. Si se quitan esas cuatro exclusiones, el gate queda en 96.8 % (627 de 648 líneas), muy arriba del umbral. `Activo` (15.6 %) puede seguir excluida hasta que entre RF-13. Acción B-01.

---

## 6. Defectos y observaciones

**Defectos (`bug`):** 6 encontrados, 5 cerrados, 1 abierto (D-06, detectado en la verificación de cierre). Cada uno está registrado como issue con la etiqueta `bug`: D-01 es el issue #54 (registrado el 17/11, al detectarse); D-02 a D-05 llevan su ID en el título (por ejemplo, `[D-02]`).

| ID | Defecto | Severidad | Cómo se detectó | Corrección | Estado |
| :--- | :--- | :--- | :--- | :--- | :--- |
| D-01 | Con un token válido, una ruta inexistente respondía 401 en lugar de 404, y un método no permitido en una ruta pública, 401 en lugar de 405 (issue #54) | Media | Pruebas de integración de autenticación (QA) | `SecurityConfig` permite el despacho de error (PR #53) | Cerrado 17/11 |
| D-02 | En el primer borrador de tickets, el usuario actual salía de una clase temporal (`UsuarioActualTemporal`): todas las peticiones actuaban como el usuario demo, sin importar el token, así que la visibilidad por rol no se aplicaba | Alta | Revisión de código de Sashid (PR #44) | `UsuarioActualJwt` toma el id y el rol del token (PR #44) | Cerrado 18/11 |
| D-03 | La semilla V4 con un ADMIN de contraseña conocida estaba en `db/migration`, así que se habría aplicado en todos los entornos; la contraseña aparecía en un comentario del repositorio público | Alta | Revisión de QA del PR #44 | Semilla movida a `db/seed-dev`, cargada solo con el perfil `dev`; contraseña fuera del comentario (PR #44) | Cerrado 18/11 |
| D-04 | Cuando dos técnicos tomaban el mismo ticket a la vez, el que perdía recibía 404 en lugar de 409 (5 de 15 rondas) | Media | Prueba exploratoria de concurrencia con PostgreSQL real (QA) | `asignar` busca el ticket por id y responde 409 si ya lo tomó otro técnico (PR #70, commit `5ed181d`) | Cerrado 19/11 |
| D-05 | La prueba `cp006TokenAlteradoResponde401` fallaba al azar (≈ 1 de cada 20 ejecuciones): alteraba el último carácter de la firma, cuyos 2 bits bajos no se usan en base64url | Media (falsos negativos en CI) | Ejecución de la suite en el equipo de QA | La prueba altera el primer carácter de la firma (PR #72) | Cerrado 20/11 |
| D-06 | Siguiendo el README, la aplicación no arranca: falta el paso de copiar `.env.example` a `.env` y definir `JWT_SECRET`, `ADMIN_EMAIL` y `ADMIN_PASSWORD`; el arranque falla con `Could not resolve placeholder 'JWT_SECRET'` | Alta | Verificación de arranque de QA el 23/11 (con las variables definidas, la app levanta y `/actuator/health` responde `UP`) | Pendiente: agregar el paso al Quickstart del README (acción B-07) | Abierto |

D-01 y D-04 son ejemplos de defectos que las pruebas unitarias no detectaban: el primero depende de la cadena real de filtros de Spring Security y el segundo, de dos transacciones concurrentes sobre la misma base.

**Observaciones abiertas (no son defectos):**

| ID | Observación | Impacto | Decide | Estado |
| :--- | :--- | :--- | :--- | :--- |
| O-01 | Un comentario **interno** marca `primera_respuesta_en` del SLA, aunque el solicitante no lo vea | Medio: afecta la métrica de primera respuesta (RF-10 y RF-15) | Fernando | Abierta |
| O-02 | El código permite dos transiciones que la tabla 7.2 del anteproyecto no menciona: el técnico asignado reabre un ticket RESUELTO y el solicitante cancela uno ASIGNADO | Bajo | Melissa (PO) | Abierta, pregunta en el PR #69 |
| O-03 | `POST /comentarios` responde 201 sin encabezado `Location`; la convención de la API lo pide al crear, aunque no existe un GET de un comentario | Bajo | Ulises | Abierta |
| O-04 | Ordenar tickets por `prioridad` sale en orden alfabético (ALTA, BAJA, CRITICA, MEDIA) y no por importancia | Bajo | Ulises | Abierta |

**Hallazgos de entorno del Sprint 1:** H-04 sigue en monitoreo (no afecta el build). H-05 y H-06 quedaron resueltos el 16/11/2026: Mockito se carga como agente (PR #52) y los 6 integrantes confirmaron `mvnw verify` con Testcontainers en `BUILD SUCCESS`.

---

## 7. Trazabilidad requisito → prueba

| Requisito | Casos del plan | Prueba de integración automatizada | Estado |
| :--- | :--- | :--- | :--- |
| RF-01 Registro | CP-001 a CP-003 | `AutenticacionIntegracionTest` | En `main` |
| RF-02 Login con JWT | CP-004 a CP-006 | `AutenticacionIntegracionTest` | En `main` |
| RF-03 Administración de usuarios | CP-007 a CP-009 | `UsuarioAdministracionIntegracionTest` | En `main` |
| RF-04 Crear ticket | CP-010 a CP-012 | `TicketIntegracionTest` | En `main` |
| RF-05 Listar y ver tickets | CP-013 a CP-016 | `TicketIntegracionTest`; CP-016 en `TicketFlujoIntegracionTest` | En `main` |
| RF-06 Asignación | CP-017 a CP-019 | `TicketFlujoIntegracionTest` | En `main` (PR #73) |
| RF-07 Comentarios | CP-020, CP-021 y CP-050 | `ComentarioIntegracionTest` | En `main` (PR #73) |
| RF-08 Máquina de estados | CP-022 a CP-025 | `TicketFlujoIntegracionTest` | En `main` (PR #73) |
| RF-13 Inventario de activos | CP-034 a CP-039 y CP-051 a CP-057 | — | Bloqueado: PR #33 |

Requisitos del parcial comprometidos hasta el Sprint 2 con al menos una prueba de integración: **8 de 9 en `main`** (RF-01 a RF-08); falta RF-13. En el Sprint 1 eran 0 de 5. El resultado obtenido de cada uno de los 57 casos del plan está en el [registro de ejecución de casos](ejecucion-casos-de-prueba.md): 32 pasaron, 3 de forma parcial, 22 sin ejecutar (SLA e inventario fuera de `main`) y 0 fallaron.

---

## 8. Riesgos y bloqueos

| Riesgo / bloqueo | Prob. | Impacto | Mitigación | Responsable |
| :--- | :--- | :--- | :--- | :--- |
| RF-13 sin integrar: no hay qué probar del inventario, y es requisito del parcial | Alta | Alto | Atender los cambios de Sashid, actualizar la rama con `main` e integrar; QA tiene los casos listos en el plan | Melissa / Sashid / Ulises (esquema) |
| CalculadoraSla (PR #60) con conflictos con `main`: el Sprint 3 depende de ella para RF-10 y RF-11 | Media | Alto | Actualizar la rama; QA la revisa en cuanto esté al día | Fernando |
| Decisiones de producto abiertas (O-01, O-02) que pueden cambiar reglas ya probadas | Media | Medio | Resolverlas antes de la review; si cambian, se ajustan las pruebas en el mismo PR | Melissa / Fernando |
| Pirámide de pruebas cargada a la integración (48 % de unitarias) | Media | Bajo | Acción B-06 | Brenda / autores de cada módulo |
| Exclusiones de JaCoCo que ya no hacen falta | Alta | Bajo | Acción B-01 | Brenda / Yahir |
| D-06: una persona nueva no puede arrancar la app siguiendo el README (falla la prueba de clonado del checklist) | Alta | Alto | Acción B-07 | Yahir / Brenda |

---

## 9. Observaciones de QA sobre el proceso

1. **El PR #44 aparece integrado con la revisión de "cambios solicitados" de Sashid.** Los puntos de su revisión sí estaban atendidos y QA los verificó antes del merge, pero la revisión no se volvió a aprobar. Cuando el revisor obligatorio no pueda volver a revisar, se descarta su revisión con un motivo escrito, o se espera su aprobación.
2. **PR encadenados con squash.** Los PR #70 y #71 partían de la rama del anterior. Al integrar con *Squash and merge*, cada uno quedó en conflicto con `main` y necesitó un rebase. Se recomienda no encadenar PR o, si es necesario, hacer rebase sobre `main` en cuanto entre el anterior.
3. **Registro de defectos a destiempo.** D-01 se registró en cuanto se detectó (issue #54), pero D-02 a D-05 se registraron al cierre del sprint, cuando ya estaban corregidos. Para el Sprint 3, cada defecto se abre como issue en cuanto se encuentra, como se hizo con el #54 (acción B-02).
4. **Revisión con pruebas exploratorias.** Correr los PR con la base real y escenarios de concurrencia antes de aprobarlos encontró D-04, que las pruebas unitarias del PR no cubrían. Se mantiene como práctica en las revisiones de PR de negocio.

---

## 10. Seguimiento de las acciones del Sprint 1

| ID | Acción | Estado | Evidencia |
| :--- | :--- | :--- | :--- |
| A-01 | Ningún cambio entra a `main` sin PR y aprobación | Cumplida | Todos los commits de `main` desde el 28/10 llegan por PR |
| A-02 | Quitar las exclusiones de entidades de JaCoCo | Parcial | `Usuario` ya no se excluye; quedan 5 (sección 5, acción B-01) |
| A-03 | Integrar SpotBugs y Checkstyle (QG-3) | Cumplida | PR #43; 0 hallazgos |
| A-04 | Confirmar Docker y Testcontainers en los 6 equipos | Cumplida | Confirmado el 16/11/2026 (H-06) |
| A-05 | Prueba de Flyway sin depender del número de migraciones | Cumplida | PR #48 |
| A-06 | Automatizar los escenarios Gherkin de autenticación | Cumplida | PR #53 (14 pruebas) |
| A-07 | Mockito como agente | Cumplida | PR #52 (H-05) |

---

## 11. Acciones de mejora para el Sprint 3

| ID | Acción | Responsable | Origen |
| :--- | :--- | :--- | :--- |
| B-01 | Quitar de JaCoCo las exclusiones de `Ticket`, `HistorialEstado`, `Comentario` y `PoliticaSla`; dejar `Activo` hasta que entre RF-13 | Brenda / Yahir (aprueba el cambio al `pom.xml`) | Sección 5 |
| B-02 | Abrir cada defecto como issue con la etiqueta `bug` en cuanto se detecte | Brenda | Observación 3 |
| B-03 | No encadenar PR; si es necesario, hacer rebase sobre `main` en cuanto entre el anterior | Todo el equipo | Observación 2 |
| B-04 | Resolver O-01 y O-02 antes de la review del Sprint 2 | Fernando / Melissa | Sección 6 |
| B-05 | Integrar RF-13 (PR #33) y automatizar sus pruebas en el mismo sprint | Melissa / Brenda | Sección 8 |
| B-06 | Cada módulo nuevo llega con sus pruebas unitarias (CalculadoraSla y `ActivoService`) | Fernando / Melissa; vigila Brenda | Sección 4.1 |
| B-07 | Agregar al Quickstart del README el paso del `.env` (D-06) y corregir las versiones (Spring Boot 4.1.2, JaCoCo 0.8.16); QA lo cierra con la prueba de clonado (CP-046) | Yahir / Brenda | Sección 6 |

---

## 12. Entregables de QA del sprint

| Entregable | Referencia | Estado |
| :--- | :--- | :--- |
| Pruebas de integración de autenticación y corrección del 401 en errores (arrastre del Sprint 1) | TID-04, PR #53 | Integrado en `main` |
| Mockito como agente (arrastre del Sprint 1) | TID-13, PR #52 | Integrado en `main` |
| Prueba de Flyway sin depender del número de migraciones (arrastre del Sprint 1) | TID-17, PR #48 | Integrado en `main` |
| Escenarios Gherkin de autenticación v0.3 (arrastre del Sprint 1) | TID-24, PR #50 | Integrado en `main` |
| Pruebas de integración de administración de usuarios (RF-03) | TID-04, PR #64 | Integrado en `main` |
| Pruebas de integración de crear y listar tickets por rol (RF-04, RF-05) y corrección de `cp006` | TID-23, PR #72 | Integrado en `main` |
| Pruebas de integración de asignación, estados y comentarios (RF-06, RF-07, RF-08) | TID-27, PR #73 | Integrado en `main` |
| Plan de pruebas v1.1.2 (CP-025) | TID-27, PR #73 | Integrado en `main` |
| Revisiones de QA de los PR #43, #44, #45, #59, #61, #69, #70 y #71 | — | Hechas |
| Pruebas del inventario de activos (RF-13) | — | Bloqueado por el PR #33 |
| Registro de ejecución de los 57 casos de prueba y evidencias de cierre | TID-20, este PR | En PR |
| Reporte de calidad del Sprint 2 | TID-20, este documento | En PR |

---

## 13. Actualización posterior al cierre (28/11/2026)

Este reporte mide el cierre del Sprint 2 (`7ac2df3`). Después cambió lo siguiente, que se medirá en el reporte del Sprint 3:

- El cálculo de SLA entró a `main` con los PR #89 (`CalculadoraSla` al crear y al cambiar la prioridad) y #90 (`RevisorSlaJob` cada 5 minutos), que reemplazan a los PR #60 y #51. El riesgo de la sección 8 sobre CalculadoraSla queda resuelto, y los casos CP-026 a CP-033 ya se pueden automatizar.
- Se integraron las actualizaciones de Dependabot de SpotBugs (#66), Checkstyle (#67), springdoc (#84) y Maven (#85), con el CI en verde.
- El inventario (PR #33) sigue abierto.

---

## 14. Historial del documento

| Versión | Fecha | Autor | Cambio |
| :--- | :--- | :--- | :--- |
| 0.9 | 22/11/2026 | Brenda | Corte intermedio del Sprint 2: pruebas, cobertura, gates, defectos, observaciones, trazabilidad, riesgos y acciones. Pendiente de actualizar al cierre con el PR #73, RF-13 y los issues |
| 1.0 | 28/11/2026 | Brenda | Versión de cierre: PR #73 integrado; verificación de cierre del 23/11 (313 de 313); D-06 y acción B-07; enlaces al registro de ejecución de casos y a las evidencias; revisiones de QA completas; actualización posterior al cierre |
