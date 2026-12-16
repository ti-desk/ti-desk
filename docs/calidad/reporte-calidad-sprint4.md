# TI-Desk · Reporte de calidad del Sprint 4

- **Documento:** Reporte de calidad del Sprint 4 (semanas 9–10, notificaciones y métricas)
- **Responsable:** Brenda Nashelly Gómez Reyes, QA
- **Historia:** TID-55 (tarea S4-18 de la hoja del sprint)
- **Respaldo:** Yahir Antonio Bautista Ramirez, DevOps / SRE
- **Referencia:** Plan de pruebas v1.1.3; documento de tareas por integrante (Sprint 4); reporte de calidad del Sprint 3 (v1.0)
- **Corte de datos:** 07/12/2026. Todas las cifras salen de `./mvnw -B clean verify` sobre `main` en `9966220` (PR #126), ejecutado en una carpeta de trabajo con Testcontainers y `postgres:16`
- **Estado:** v1.0 al corte de la entrega del 07/12/2026. El sprint cierra el 18/12; lo que entre después se registra en el siguiente reporte
- **Evidencia:** [prueba de clonado en limpio (CP-046)](evidencias/sprint4-cp046-clon-limpio.md) con 5 capturas (las que muestran la contraseña de la demo o un token se conservan fuera del repositorio), y los PR #126, #127, #128, #132, #133, #134, #135, #137, #139 y #141

---

## 1. Resumen ejecutivo

- Desde el reporte anterior entraron a `main` las notificaciones por correo (RF-12, PR #128), el cierre automático a los 5 días (RF-09, PR #137), la corrección de la primera respuesta del SLA y de la reapertura por el técnico (O-01 y O-02, PR #139), el escaneo con Trivy (PR #132), el perfil `dev` por defecto en el compose (PR #141) y la baja lógica de activos con búsqueda por etiqueta o serie (PR #126, que completa RF-13).
- **La suite tiene 560 pruebas: 559 pasan y 1 está desactivada**, con 0 fallos, 0 errores y `BUILD SUCCESS` en 2 min 12 s. Al cierre del Sprint 3 eran 464.
- La cobertura de líneas del gate es de **96.2 %** (1 080 de 1 123; umbral: 60 %). SpotBugs: 0 hallazgos.
- **CP-046 pasó el 07/12**: un clon nuevo de `main` (`9966220`), sin archivo `.env` y sin editar nada, levanta con `docker compose up -d --build`. Los tres inicios de sesión (admin, usuario y técnico) responden 200, la semilla trae 19 tickets y 10 activos, y el cierre automático cerró el ticket `TID-2026-00014` y mandó el correo, visible en Mailpit. Con esto se cierra **D-06**.
- **D-07** (etiqueta repetida) quedó corregido en el código: el servicio revisa la etiqueta y el manejador de errores responde 409. Sigue abierto de forma administrativa porque la prueba `cp035` continúa con `@Disabled`.
- **No entró en este sprint:** RF-14 (tickets de un activo). RF-15 (endpoint de indicadores) y RF-16 (métricas de negocio) pasan al Sprint 5, según Yahir; el servicio de indicadores ya existe y está probado, pero no tiene controlador.

---

## 2. Objetivos de QA del sprint

| Objetivo | Estado | Evidencia |
| :--- | :--- | :--- |
| S4-15 Pruebas de correo (destinatario y contenido) | Hecho: 22 pruebas (10 del listener, 6 de plantillas y 6 con Mailpit) | PR #128, aprobado por QA e integrado el 06/12 |
| S4-16 Pruebas del cierre automático a los 5 días (reloj fijo y base real) | Hecho: 15 pruebas, 9 unitarias con reloj fijo y 6 de integración con la base real. Cubren el plazo exacto (un segundo antes no cierra), tickets en otros estados, reapertura por el solicitante, segunda corrida y que un ticket cerrado no se reabre | PR #137, aprobado por QA e integrado |
| S4-17 Validar burndown y velocidad del sprint en el libro de Fernando | Hecho (corte 06/12): 32 puntos totales, 6 hechos, 26 restantes; línea ideal de 3.2 puntos por día hábil del 07 al 18/12; observaciones enviadas a Fernando | Libro "Sprint 4 - Burndown, velocidad y riesgos" |
| S4-18 Reporte de calidad del sprint | Hecho | Este documento (TID-55) |
| CP-046 Prueba de clonado en limpio (arrastre del Sprint 3) | Hecho: pasó el 07/12 | [`evidencias/sprint4-cp046-clon-limpio.md`](evidencias/sprint4-cp046-clon-limpio.md) |
| Adicional: pruebas del servicio de indicadores | Integrado el 06/12: 3 pruebas de integración (ciclo de vida real del ticket, cumplimiento de SLA y top de activos) | PR #134 (TID-51) |

---

## 3. Requisitos del Sprint 4

| Requisito | Responsable | Estado a 07/12 |
| :--- | :--- | :--- |
| RF-09 Cierre automático | Fernando | Integrado (PR #137). Demostrado en CP-046: el ticket `TID-2026-00014` pasó a `CERRADO` y el log del job dice "Cierre automático: 1 ticket(s) cerrado(s)" |
| RF-12 Notificaciones por correo | Fernando | Integrado (PR #128). El correo de cierre llegó a `docente.prueba@unistmo.edu.mx` y se ve en Mailpit |
| RF-13 Inventario de activos (arrastre) | Melissa | Completo en `main` (PR #126): edición, baja lógica a estado `BAJA` y búsqueda por `etiqueta` y `serie`. Faltan pruebas dedicadas (O-08) |
| RF-14 Tickets de un activo | Melissa | No entró. El método del historial por activo (issue #120) devolvía la entidad `Ticket` en lugar de un DTO (ADR-002), lo que podía exponer datos del solicitante, como su `passwordHash`. Se quitó del PR #126 antes de integrarlo y se retoma con DTO |
| RF-15 Endpoint de indicadores | Yahir | Servicio y consultas listos (PR #115 y #134), sin controlador; empieza en el Sprint 5 según Yahir |
| RF-16 Métricas de negocio | Yahir | Sin implementar (`/actuator/prometheus` ya está expuesto); empieza en el Sprint 5 según Yahir |
| Correcciones de SLA (O-01, O-02) | Ulises | Integrado (PR #139): solo un comentario público marca la primera respuesta y el técnico ya no reabre un ticket resuelto |

---

## 4. Quality gates

| # | Gate | Umbral | Estado al 07/12/2026 |
| :--- | :--- | :--- | :--- |
| QG-1 | Compilación y pruebas | 100 % en verde | Cumple: 559 de 560 pasan, 0 fallos y 0 errores; 1 desactivada por D-07. El CI exige el check `build-and-test` para integrar |
| QG-2 | Cobertura de líneas (JaCoCo) | ≥ 60 % parcial; ≥ 80 % en servicios (final) | Cumple: 96.2 % en el gate (Sprint 3: 96.7 %). Las clases `*Service` están en 97.2 % (316 de 325 líneas; Sprint 3: 99.2 %). Instrucciones 96.6 %, ramas 88.0 %, métodos 95.5 % |
| QG-3 | Análisis estático | Sin bloqueantes ni críticos | Cumple: SpotBugs 0 hallazgos; Checkstyle 0 violaciones de severidad `error` (la que rompe el build). Checkstyle reporta además 1 720 advertencias de estilo que no rompen el build |
| QG-4 | Dependencias e imagen | Sin críticas ni altas | Escaneo con Trivy integrado al CI (PR #132, ya en `main`) y Dependabot activo. En este corte QA no revisó el resultado del escaneo sobre `main` (sección 7) |
| QG-5 | Revisión de código | ≥ 1 aprobación de otro integrante | Activo. `main` exige PR, una aprobación de otra persona, que se descarte la aprobación si hay cambios nuevos, el check `build-and-test`, conversaciones resueltas, historial lineal y no permite force push |

---

## 5. Pruebas

Ejecución del 07/12/2026: `.\mvnw.cmd -B clean verify` sobre `main` en `9966220`. Resultado: **560 pruebas, 0 fallos, 0 errores, 1 omitida**, `BUILD SUCCESS` en 2 min 12 s, todas las reglas de JaCoCo cumplidas y 0 hallazgos de SpotBugs.

| Nivel | Clases | Pruebas | Proporción | Tiempo |
| :--- | ---: | ---: | ---: | ---: |
| Unitarias (JUnit 5 + Mockito) | 22 | 240 | 43 % | ≈ 3 s |
| Rebanada (`@WebMvcTest`) | 6 | 86 | 15 % | ≈ 4 s |
| Integración (`@SpringBootTest` + Testcontainers) | 18 | 234 (1 omitida) | 42 % | ≈ 92 s |
| **Total** | **46** | **560** | Fallos: 0; omitida: 1 | |

Criterio de clasificación de este corte: cuenta como integración toda clase que levanta el contexto completo de Spring con Testcontainers (las que heredan de `IntegracionBaseTest`, como `ActivoControllerTest`, `GeneradorFolioTest` o `TicketSpecificationsTest`); rebanada es lo que usa `@WebMvcTest`; el resto es unitario. Con este criterio, las cifras por nivel no se comparan uno a uno con las del Sprint 3 (190, 75 y 199), pero el total sí: de 464 a 560, **96 pruebas nuevas**.

**Pruebas por módulo nuevo del sprint**

| Módulo | Clases | Pruebas |
| :--- | :--- | ---: |
| Correo (RF-12) | `NotificacionListenerTest`, `PlantillasCorreoTest`, `NotificacionMailpitIntegracionTest` | 22 |
| Cierre automático (RF-09) | `CierreAutomaticoJobTest`, `CierreAutomaticoIntegracionTest` | 15 |
| Indicadores | `IndicadoresTicketServiceTest`, `IndicadoresTicketIntegracionTest`, `IndicadoresFlujoIntegracionTest` | 16 |

**Evaluación de QA:** la acción C-08 pedía que las notificaciones y los indicadores llegaran con pruebas unitarias; se cumplió en ambos módulos y también en el cierre automático. La proporción de unitarias (43 %) sube un poco respecto al Sprint 3 (41 %), y sumando las de rebanada la base sigue siendo mayor que la integración (58 % frente a 42 %). El tiempo total se mantiene en poco más de 2 minutos.

### 5.1 Prueba de clonado en limpio (CP-046)

Clon nuevo de `main` (`9966220`) en una carpeta temporal, en Windows con Docker Desktop, sin `.env`.

| Comprobación | Resultado |
| :--- | :--- |
| El clon queda en el commit esperado | Pasó |
| `db` y `mail` healthy, `api` Up | Pasó |
| Swagger abre en `localhost:8080/swagger-ui.html` | Pasó |
| Inicio de sesión con admin, usuario y técnico: 200 con token Bearer | Pasó |
| Mailpit abre en `localhost:8025` | Pasó |
| Datos demo: `totalElementos` 19 en tickets y 10 activos | Pasó |
| RF-09: el ticket `TID-2026-00014` aparece `CERRADO` y el job lo registra en el log | Pasó |

El detalle y las capturas están en [`evidencias/sprint4-cp046-clon-limpio.md`](evidencias/sprint4-cp046-clon-limpio.md).

---

## 6. Defectos y observaciones

| ID | Descripción | Severidad | Estado |
| :--- | :--- | :--- | :--- |
| D-06 | Con un clon limpio el contenedor no arrancaba: `JWT_SECRET`, `ADMIN_EMAIL` y `ADMIN_PASSWORD` llegaban vacíos (issue #96) | Alta | **Cerrado.** Corregido con los valores de demo en `docker-compose.yml` y el perfil `dev` por defecto (PR #132 y #141). Verificado con CP-046 el 07/12 |
| D-07 | Etiqueta de activo repetida respondía 500 en lugar de 409 (issue #106) | Media | **Corregido en el código** (`ActivoService.crear` revisa la etiqueta sin distinguir mayúsculas y `ManejadorErrores` responde 409). **Abierto en pruebas:** `cp035` en `InventarioIntegracionTest` sigue con `@Disabled`, así que ninguna prueba automática confirma el 409 |
| O-07 | RF-13 incompleto (issue #107) | Alta | **Cerrado** con el PR #126: edición (PUT), baja lógica (DELETE, solo ADMIN) y búsqueda por `etiqueta` y `serie` |
| O-08 | Sin pruebas dedicadas para la baja lógica (que el estado quede en `BAJA`) ni para la búsqueda por etiqueta o serie. Hoy solo la prueba de protección cubre que el DELETE de un ADMIN responda 204 | Media | Abierto |
| O-09 | Residuos en `ActivoController`: imports comentados y un Javadoc de la baja que dice `INACTIVO` cuando el código usa `EstadoActivo.BAJA` | Baja | Abierto |
| O-10 | RF-14: el método del historial por activo (issue #120) devolvía la entidad `Ticket`. Con la entidad en la respuesta puede salir el `passwordHash` del solicitante (ADR-002: las entidades no salen del servicio) | Alta | Se quitó del PR #126 antes de integrarlo, así que no está en `main`. Al retomarlo debe usar un DTO y llevar una prueba de que el cuerpo no contiene `passwordHash` |
| O-01, O-02 | La primera respuesta del SLA se marcaba con comentarios internos y el técnico podía reabrir un ticket resuelto | Media | **Cerrados** con el PR #139 |
| O-05 | Comparaciones de fechas del SLA con tolerancia y `cp033` intermitente | Media | **Cerrado** con los PR #111 y #133 |

---

## 7. Riesgos

| Riesgo | Prob. | Impacto | Mitigación |
| :--- | :--- | :--- | :--- |
| El contenedor de la entrega no arranca en la computadora del profesor | Baja | Alto | CP-046 pasó el 07/12 sobre `main`. Repetirla si `main` cambia antes de entregar |
| D-07 se considera cerrado sin prueba que lo respalde | Media | Medio | Revisar a mano (dos `POST /api/v1/activos` con la misma etiqueta: el segundo debe dar 409) y quitar `@Disabled` de `cp035` en un PR pequeño |
| RF-14, RF-15 y RF-16 sin código al corte | Alta | Alto | RF-15 y RF-16 pasan al Sprint 5 según Yahir. RF-14 debe replanificarse con Fernando y retomarse con DTO (O-10) |
| Resultado de Trivy sin revisar sobre `main` | Media | Medio | Revisar el escaneo del PR #132 y de los siguientes PR antes de la siguiente entrega |
| `JWT_SECRET` y credenciales del administrador de demo viven en `docker-compose.yml` | Alta | Bajo en la demo; alto en producción | Decisión del equipo para tener "cero configuración". Para producción hay que sobrescribirlos con variables de entorno y rotar el secreto |

---

## 8. Entregables de QA del sprint

| Entregable | Referencia | Estado |
| :--- | :--- | :--- |
| Fechas del SLA sin tolerancia y `cp033` estable (O-05) | TID-50, PR #133 | Integrado |
| Pruebas de indicadores | TID-51, PR #134 | Integrado el 06/12 |
| Reporte de calidad del Sprint 3 v1.0 | TID-52, PR #135 | Integrado |
| Aclaración del atajo del ADMIN y del ADR-003 en la prueba de punta a punta | TID-49, PR #127 | Integrado |
| Revisión de QA del PR #128 (correos) | PR #128 | Aprobado e integrado el 06/12 |
| Revisión de QA del PR #132 (Docker, README, Trivy) | PR #132 | Cambios solicitados y luego integrado |
| Revisión de QA del PR #137 (cierre automático) | PR #137 | Aprobado e integrado |
| Revisión de QA del PR #139 (O-01 y O-02) | PR #139 | Revisado después de integrarse: correcto |
| Revisión de QA del PR #126 (baja lógica de activos) | PR #126 | Se pidieron cambios (conflicto, import duplicado, versión errónea de `TicketRepository` y un método que devolvía la entidad); integrado ya corregido |
| Revisión de los PR #123, #124 y #140 | PR #123, #124, #140 | Cerrados sin integrar |
| Prueba de clonado en limpio (CP-046) | Issue #96 | Hecha el 07/12, con evidencia |
| Reporte de calidad del Sprint 4 | TID-55 (S4-18), este documento | Hecho |

---

## 9. Acciones de mejora para el Sprint 5

| ID | Acción | Responsable |
| :--- | :--- | :--- |
| D-01 | Una sola lista de criterios por PR antes de pedir cambios (evitar pedir lo contrario en revisiones distintas) | Todo el equipo; vigila Brenda |
| D-02 | Pruebas del endpoint de indicadores (con su acceso solo ADMIN) y de las métricas en cuanto entren sus PR | Brenda |
| D-03 | Prueba de carga con k6 (issue #122) | Brenda / Ulises |
| D-04 | Que cada PR cite el ID de la hoja de tareas del sprint (S4-XX o S5-XX) además del TID | Todo el equipo |
| M-05 | Quitar `@Disabled` de `cp035` una vez confirmado el 409 a mano | Melissa, con revisión de Brenda |
| M-06 | Pruebas de la baja lógica (estado `BAJA`) y de la búsqueda por etiqueta y serie (O-08) | Brenda |
| M-07 | Retomar RF-14 con DTO y una prueba de que el cuerpo no contiene `passwordHash` (O-10) | Melissa |
| M-08 | Limpiar los imports comentados y el Javadoc de `ActivoController` (O-09) | Melissa |
| M-09 | Revisar el resultado de Trivy en cada PR y repetir CP-046 antes de cada entrega | Yahir / Brenda |

---

## 10. Historial del documento

| Versión | Fecha | Autor | Cambio |
| :--- | :--- | :--- | :--- |
| 0.1 | 06/12/2026 | Brenda | Borrador del Sprint 4 con los datos al corte |
| 1.0 | 07/12/2026 | Brenda | Cifras de `verify` sobre `main` en `9966220`, resultado de CP-046, estado final de defectos y requisitos |
