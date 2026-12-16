# ADR-007: Comunicación entre módulos con eventos de aplicación

- **Estado:** Propuesto
- **Fecha:** 5 de diciembre de 2026
- **Responsable:** Fernando (Project Manager / Scrum Master), con Ulises (modelo de datos y módulo de tickets) y revisión de Sashid (Arquitecto de software / Líder técnico)

## Contexto

En el Sprint 4 el sistema empieza a mandar correos (RF-12): al solicitante
en cada cambio de estado de su ticket y al técnico cuando le asignan un
ticket o cuando su ticket vence el SLA. Quien sabe que un ticket cambió de
estado es el módulo de tickets, pero mandar correos no es su trabajo. El
ADR-002 pide que los módulos queden separados y que cada capa conozca solo
lo que necesita, así que había que decidir cómo se avisa de un módulo a
otro sin acoplarlos.

Además, RF-09 (cierre automático) y el revisor de SLA (RF-11) cambian
tickets sin que nadie haga una petición HTTP, y RF-16 (indicadores)
también querrá enterarse de los cambios. Si cada uno se engancha por su
cuenta dentro de `TicketService`, ese servicio termina conociendo a todos.

## Decisión

El módulo que cambia algo **publica un evento de aplicación** de Spring
(`ApplicationEventPublisher`) y los módulos interesados lo **escuchan**.
Quien publica no sabe quién escucha.

1. **Eventos.** Son `record` inmutables, con los datos ya resueltos (folio,
   título, nombre y correo de las personas, estados). No llevan entidades
   JPA, así que se pueden leer después del commit sin sesión abierta.
   - `TicketEstadoCambiadoEvent` y `TicketAsignadoEvent`, en
     `ticket.evento`, los publica `MaquinaEstadosTicket` en cada cambio de
     estado, asignación y reasignación (PR #114, Ulises).
   - `TicketSlaVencidoEvent`, en `sla`, lo publica `RevisorSlaJob` una sola
     vez por ticket, cuando lo marca como vencido.
2. **Escucha.** `NotificacionListener` (módulo `notificacion`) usa
   `@TransactionalEventListener(phase = AFTER_COMMIT, fallbackExecution = true)`.
   Así el correo solo sale si la transacción terminó bien (si se revierte,
   por ejemplo con el 409 del bloqueo optimista, no se avisa de algo que no
   pasó), y también funciona cuando el evento se publica sin transacción,
   como en el revisor de SLA.
3. **Dirección de las dependencias.** El módulo de tickets no menciona al
   de notificaciones. Notificaciones solo importa los eventos y los enums
   de estado y prioridad que viajan en ellos; nunca repositorios, servicios
   ni entidades de tickets.
4. **Un correo que falla no deshace nada.** Si el servidor de correo no
   responde, el listener lo registra en el log y el cambio del ticket queda
   como estaba.
5. **Contrato.** Los campos de los eventos son el contrato entre módulos.
   Cambiarlos requiere avisar a quien los escucha y ajustar sus pruebas.

## Alternativas consideradas

1. **Llamada directa desde `TicketService` al servicio de correo:** es lo
   más corto de escribir, pero el módulo de tickets queda atado al de
   notificaciones y cada nuevo interesado (indicadores, auditoría) obliga a
   editar el servicio de tickets. Además, una falla del servidor de correo
   podría tumbar el cambio de estado.
2. **Cola de mensajes (RabbitMQ, Kafka):** desacopla y reintenta, pero
   añade un servicio más que desplegar y mantener, algo desproporcionado
   para un solo proceso y un equipo de seis.
3. **Tabla de salida (outbox) con un proceso que envía los pendientes:** es
   la opción más robusta, porque no pierde correos si la aplicación se
   cae, pero requiere una migración y un job adicional. Queda como mejora
   si se necesita.
4. **Eventos de aplicación de Spring (elegida):** no agrega dependencias ni
   infraestructura, se prueba con el mismo contexto de Spring y deja a los
   módulos sin conocerse.

## Consecuencias

**Positivas**
- El módulo de tickets queda sin referencias a notificaciones, y se puede
  agregar otro oyente (indicadores, auditoría) sin tocarlo.
- Los cambios hechos por el sistema (cierre automático, SLA) avisan con el
  mismo mecanismo que los hechos por una persona.
- Se prueba con un Mailpit real que cada correo llega a quien debe y con el
  contenido correcto.

**Negativas / riesgos**
- El envío ocurre en el mismo hilo de la petición, después del commit; un
  servidor de correo lento hace lenta esa respuesta.
- Si la aplicación se cae entre el commit y el envío, ese correo se pierde:
  no hay reintentos.
- Los eventos son un contrato implícito; si cambian sus campos, el oyente
  se rompe al compilar o en sus pruebas.

**Mitigación**
- Las pruebas de `NotificacionListener` y las de integración con Mailpit
  detectan cambios en el contrato.
- Si los correos perdidos o la lentitud resultan un problema, pasar a envío
  asíncrono o a una tabla de salida sin cambiar a los publicadores.
- Revisar el ADR en la retrospectiva si aparece un tercer oyente.
