# TI-Desk · Ejecución de casos de prueba

- **Documento:** Registro de ejecución de los casos de prueba del Plan de pruebas v1.1.2 (sección 7)
- **Responsable:** Brenda Nashelly Gómez Reyes, QA
- **Ejecución:** 23/11/2026, `./mvnw -B clean verify` sobre `main` en el commit `7ac2df3` (PR #73)
- **Entorno:** Ubuntu 24.04, OpenJDK 21.0.13, Maven 3.10.0 (wrapper), Docker 29.10.0, Testcontainers con `postgres:16`
- **Evidencia:** [`evidencias/sprint2-mvn-verify.txt`](evidencias/sprint2-mvn-verify.txt) y capturas de JaCoCo en [`assets/capturas/calidad/`](../../assets/capturas/calidad/)

---

## 1. Resumen

De los 57 casos del plan, **32 pasaron**, 3 pasaron de forma parcial y 22 no se ejecutaron todavía. Ningún caso falló. Los casos sin ejecutar son de SLA (CP-026 a CP-033) e inventario (CP-034 a CP-039 y CP-051 a CP-057): su código todavía no está en `main` (PR #60 y PR #33).

| Resultado | Casos | Significado |
| :--- | ---: | :--- |
| Pasó | 32 | La prueba automatizada existe y pasó en la ejecución del 23/11/2026 |
| Parcial | 3 | Pasó lo que está automatizado, pero no cubre todo lo que pide el caso |
| No ejecutado | 20 | El código que se prueba no está en `main` |
| No verificado | 1 | No depende de una prueba automatizada; falta revisar la configuración |
| Pendiente (manual) | 1 | Prueba manual programada para el Sprint 3 |
| Falló | 0 | — |
| **Total** | **57** | |

Tipos de prueba: U = unitaria, S = de rebanada (`@WebMvcTest`, `@DataJpaTest`), I = integración con Testcontainers, SEG = seguridad.

---

## 2. Autenticación y usuarios (RF-01 a RF-03)

| Caso | RF | Entrada | Resultado esperado | Prueba automatizada | Resultado obtenido |
| :--- | :--- | :--- | :--- | :--- | :--- |
| CP-001 | RF-01 | Registro con datos válidos | 201; rol USUARIO; contraseña con BCrypt | `AutenticacionIntegracionTest.cp001RegistroValidoGuardaHashBcryptConRolUsuarioYActivo` | Pasó |
| CP-002 | RF-01 | Registro con correo existente | 409 con ProblemDetail | `AutenticacionIntegracionTest.cp002CorreoDuplicadoResponde409SinCrearSegundoUsuario` | Pasó |
| CP-003 | RF-01 | Correo inválido o campos vacíos | 400 con detalle por campo | `AutenticacionIntegracionTest.cp003ContrasenaDebilResponde400ConDetalleEnErroresYNoCreaUsuario`; `RegistroRequestTest` (17 pruebas) | Pasó |
| CP-004 | RF-02 | Login con credenciales correctas | 200 con JWT de 30 min | `AutenticacionIntegracionTest.cp004LoginCorrectoDevuelveTokenBearerQueExpiraEn30MinutosYNoLlevaElRol` | Pasó |
| CP-005 | RF-02 | Login con contraseña incorrecta | 401 | `AutenticacionIntegracionTest.cp005LoginIncorrectoRespondeElMismo401ExistaONoElCorreo` | Pasó |
| CP-006 | RF-02 | Token expirado o alterado | 401 | `AutenticacionIntegracionTest.cp006TokenAlteradoResponde401`; `JwtServiceTest` | Pasó |
| CP-007 | RF-03 | ADMIN cambia el rol de un usuario | 200; el nuevo rol aplica después | `UsuarioAdministracionIntegracionTest.cp007ElCambioDeRolSeAplicaEnLaSiguientePeticionConElMismoToken` | Pasó |
| CP-008 | RF-03 | USUARIO o TECNICO administra usuarios | 403 | `UsuarioAdministracionIntegracionTest.cp008Cp042UsuarioYTecnicoNoPuedenAdministrarUsuarios` | Pasó |
| CP-009 | RF-03 | ADMIN desactiva un usuario | No puede iniciar sesión | `UsuarioAdministracionIntegracionTest.cp009AdminDesactivaUnUsuarioYEsteQuedaFueraConSuTokenYEnElLogin`; `AutenticacionIntegracionTest.cp009UsuarioDesactivadoNoPuedeIniciarSesion` | Pasó |

## 3. Tickets (RF-04 a RF-08)

| Caso | RF | Entrada | Resultado esperado | Prueba automatizada | Resultado obtenido |
| :--- | :--- | :--- | :--- | :--- | :--- |
| CP-010 | RF-04 | Crear ticket válido | 201, `Location`, folio `TID-AAAA-NNNNN` | `TicketIntegracionTest.cp010CrearTicketResponde201ConLocationFolioYFechaLimiteDeSla` | Pasó |
| CP-011 | RF-04 | Sin título o prioridad inválida | 400 con detalle por campo | `TicketIntegracionTest.cp011CrearTicketSinTituloResponde400ConDetallePorCampoYNoGuardaNada`; `cp011CrearTicketConPrioridadInexistenteResponde400` | Pasó |
| CP-012 | RF-04 | Creación concurrente | Folios consecutivos sin duplicados | `TicketIntegracionTest.cp012FoliosConsecutivosYUnicosAunqueSeCreenAlMismoTiempo`; `GeneradorFolioTest` | Pasó |
| CP-013 | RF-05 | USUARIO lista tickets | Solo ve los propios | `TicketIntegracionTest.cp013ElUsuarioSoloVeLosTicketsQueCreo`; `cp013ElUsuarioNoVeTicketsAjenosNiFiltrandoPorTecnico` | Pasó |
| CP-014 | RF-05 | TECNICO lista tickets | Sin asignar y los suyos | `TicketIntegracionTest.cp014ElTecnicoVeLosSuyosYLosSinAsignarPeroNoLosDeOtroTecnico`; `TicketSpecificationsTest` | Pasó |
| CP-015 | RF-05 | ADMIN con filtros y paginación | Resultados correctos y paginados | `TicketIntegracionTest.cp015ElAdminVeTodoYFiltraPorTecnicoConPaginacion`; `cp015ElAdminCombinaFiltrosDeEstadoPrioridadYVencido` | Pasó |
| CP-016 | RF-05 | USUARIO pide un ticket ajeno | 404 | `TicketFlujoIntegracionTest.cp016ElUsuarioRecibe404AlPedirElDetalleDeUnTicketAjeno`; `cp016ElTecnicoNoVeElDetalleDeUnTicketDeOtroTecnicoPeroSiUnoSinAsignar` | Pasó |
| CP-017 | RF-06 | ADMIN asigna un técnico | ASIGNADO y registro en historial | `TicketFlujoIntegracionTest.cp017ElAdminAsignaUnTecnicoYQuedaEnElHistorialConSuMotivo`; `cp017LaReasignacionDelAdminTambienQuedaEnElHistorial` | Pasó |
| CP-018 | RF-06 | TECNICO se autoasigna | ASIGNADO | `TicketFlujoIntegracionTest.cp018ElTecnicoSeAutoasignaSinMandarCuerpo` | Pasó |
| CP-019 | RF-06 | Dos técnicos asignan a la vez | Uno gana; el otro recibe 409 | `TicketFlujoIntegracionTest.cp019DosOMasTecnicosTomanElMismoTicketAlMismoTiempoYSoloUnoGana`; `cp019ElTecnicoQueLlegaTardeRecibe409ConElMotivo` | Pasó |
| CP-020 | RF-07 | Comentario público | Lo ven todos los que tienen acceso | `ComentarioIntegracionTest.cp020ElComentarioPublicoLoVenTodosLosQueTienenAccesoAlTicket`; `cp020LosComentariosSalenEnOrdenDeCreacion` | Pasó |
| CP-021 | RF-07 | Comentario interno | No lo ve el USUARIO | `ComentarioIntegracionTest.cp021ElComentarioInternoNoLoVeElUsuarioNiEnLaListaNiEnElDetalle`; `cp021ElUsuarioNoPuedeEscribirComentariosInternos` | Pasó |
| CP-022 | RF-08 | Cada transición permitida | Cambia el estado y queda en historial | `MaquinaEstadosTicketTest` (17 pruebas); `TicketFlujoIntegracionTest.cp022FlujoCompletoConReaperturaYCierreDejaTodoEnElHistorial` y 2 más | Pasó |
| CP-023 | RF-08 | Transición no permitida | 409 con la regla | `MaquinaEstadosTicketTest.rechazaTransicionesFueraDelDiagrama`; `TicketFlujoIntegracionTest.cp023TransicionNoPermitidaResponde409ConLaReglaYNoCambiaNada` y 2 más | Pasó |
| CP-024 | RF-08 | Estados finales | Ninguna transición | `MaquinaEstadosTicketTest.unEstadoFinalNoCambia`; `TicketFlujoIntegracionTest.cp024UnTicketCerradoNoAdmite…` y `cp024UnTicketCanceladoNoAdmite…` | Pasó |
| CP-025 | RF-08 | TECNICO no asignado cambia el estado | 404 si es de otro técnico; 403 si no tiene técnico | `TicketFlujoIntegracionTest.cp025ElTecnicoNoAsignadoNoPuedeCambiarElEstado`; `cp025ElSolicitanteNoPuedeResolverSuPropioTicket` | Pasó |
| CP-049 | RF-04 | Ticket con activo inexistente | 404 | `TicketIntegracionTest.crearTicketConActivoInexistenteResponde404YNoGuardaNada` | Pasó |
| CP-050 | RF-07 | USUARIO comenta un ticket ajeno | 404 | `ComentarioIntegracionTest.cp050ElUsuarioRecibe404AlComentarOListarUnTicketAjeno`; `cp050ElTecnicoRecibe404ConLosComentariosDeUnTicketDeOtroTecnico` | Pasó |

## 4. SLA (RF-10 y RF-11)

| Caso | RF | Entrada | Resultado esperado | Prueba automatizada | Resultado obtenido |
| :--- | :--- | :--- | :--- | :--- | :--- |
| CP-026 | RF-10 | Fecha límite por prioridad | `fechaLimite = creadoEn + horasResolucion` | `TicketServiceTest.calculaLaFechaLimiteSegunLaPrioridad`; `TicketIntegracionTest.cp010…` | Parcial: se calcula al crear; `CalculadoraSla` está en el PR #60 |
| CP-027 | RF-10 | Cambio de prioridad | Se recalcula la fecha límite | — | No ejecutado: funcionalidad pendiente |
| CP-028 | RF-10 | Cambio en `politica_sla` | El cálculo usa la tabla | — | No ejecutado |
| CP-029 | RF-11 | Ticket activo pasado de fecha | Vencido | — | No ejecutado: PR #60 |
| CP-030 | RF-11 | Ticket final pasado de fecha | No vencido | — | No ejecutado: PR #60 |
| CP-031 | RF-11 | Ticket al 80 % del tiempo | En riesgo | — | No ejecutado: PR #60 |
| CP-032 | RF-11 | Job `@Scheduled` | Idempotente | — | No ejecutado: el job es del Sprint 3 |
| CP-033 | RF-10 | Fechas en UTC | Sin desfase | — | No ejecutado: `ClockConfig` UTC en el PR #51 |

## 5. Inventario (RF-13)

| Caso | RF | Entrada | Resultado esperado | Prueba automatizada | Resultado obtenido |
| :--- | :--- | :--- | :--- | :--- | :--- |
| CP-034 a CP-039 | RF-13 | Alta, duplicado, edición, baja lógica, búsqueda y permisos | 201, 409, 200, BAJA, activo correcto, 200/403 | — | No ejecutado: el módulo está en el PR #33, sin integrar |
| CP-040 | RF-04 | Ticket ligado a un activo | Se asocia | `TicketIntegracionTest.cp010CrearTicketConUnActivoExistenteLoVincula` | Pasó |
| CP-051 a CP-057 | RF-13 | Datos inválidos, responsable o activo inexistente, BAJA por edición, listados y búsquedas | 400, 404, 200 con página vacía | — | No ejecutado: PR #33 |

## 6. Seguridad transversal, humo y arranque

| Caso | Entrada | Resultado esperado | Prueba automatizada | Resultado obtenido |
| :--- | :--- | :--- | :--- | :--- |
| CP-041 | Endpoints de `/api/v1` sin token | 401, excepto registro y login | `AutenticacionIntegracionTest.cp041…` (2); `TicketIntegracionTest.cp041…`; `UsuarioAdministracionIntegracionTest.cp041…` | Pasó |
| CP-042 | Endpoints con un rol sin permiso | 403 | `UsuarioAdministracionIntegracionTest.cp008Cp042…` y `cp042…`; `ComentarioIntegracionTest.cp021ElUsuarioNoPuedeEscribirComentariosInternos` | Parcial: falta un barrido de todos los endpoints |
| CP-043 | Respuestas de error | `application/problem+json` | `ProblemDetailSeguridadTest`; `AutenticacionIntegracionTest.cp041RutaProtegidaSinTokenResponde401ConProblemJson`; `TicketIntegracionTest.listarConFiltroInvalidoResponde400ConProblemDetail` | Parcial: se prueba por muestreo, no en cada endpoint |
| CP-044 | Logs de login y registro | Sin contraseñas ni tokens | `AutenticacionIntegracionTest.cp044RegistroYLoginNoEscribenContrasenaNiTokenEnLosLogs` | Pasó |
| CP-045 | Repositorio | Sin secretos | — | No verificado: falta confirmar con Yahir que el escaneo de secretos de GitHub está activo |
| CP-046 | `docker compose up` en máquina limpia | App, BD y Mailpit levantan | Manual | Pasó el 07/12/2026 sobre `main` en `9966220`; evidencia en [`evidencias/sprint4-cp046-clon-limpio.md`](evidencias/sprint4-cp046-clon-limpio.md) |
| CP-047 | `GET /actuator/health` | `UP` | `InfraestructuraTest.actuatorHealthResponde200ConEstadoUp` | Pasó |
| CP-048 | Migraciones en BD vacía | V1..Vn sin errores; `validate` sin diferencias | `InfraestructuraTest.flywayCreoLasTablasDelModelo`; `flywayAplicoTodasLasMigracionesSinErrores`; `losIndicesDeV2Existen` | Pasó |

---

## 7. Historial del documento

| Versión | Fecha | Autor | Cambio |
| :--- | :--- | :--- | :--- |
| 1.0 | 23/11/2026 | Brenda | Primera ejecución registrada de los 57 casos del plan v1.1.2, con resultado obtenido y prueba que cubre cada caso |
