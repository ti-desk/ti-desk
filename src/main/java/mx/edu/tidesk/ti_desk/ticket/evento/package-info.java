/**
 * Eventos de aplicación que publica el módulo de tickets (Sprint 4).
 *
 * <p>Los publica {@link mx.edu.tidesk.ti_desk.ticket.MaquinaEstadosTicket} en cada cambio de
 * estado y en cada asignación o reasignación, para que otros módulos (notificaciones RF-12,
 * métricas RF-16) reaccionen sin que el módulo de tickets los conozca.
 *
 * <p>Los eventos son records inmutables con los datos ya resueltos (folio, correos, nombres);
 * no llevan entidades JPA, así que se pueden leer después del commit sin sesión abierta.
 *
 * <p>Recomendación para quien escuche: usar
 * {@code @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)}. Así, si la
 * transacción se revierte (por ejemplo, el 409 del bloqueo optimista), no se manda ningún correo.
 */
package mx.edu.tidesk.ti_desk.ticket.evento;
