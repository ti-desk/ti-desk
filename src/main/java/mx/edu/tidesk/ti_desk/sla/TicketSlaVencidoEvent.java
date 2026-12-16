package mx.edu.tidesk.ti_desk.sla;

import java.time.Instant;

import mx.edu.tidesk.ti_desk.ticket.Prioridad;
import mx.edu.tidesk.ti_desk.ticket.evento.ParticipanteTicket;

/**
 * Se publica una sola vez por ticket, cuando el revisor de SLA (RF-11) lo marca como vencido.
 * Lo usa RF-12 para avisar al técnico asignado.
 *
 * @param ticketId       id del ticket
 * @param folio          folio TID-AAAA-NNNNN
 * @param titulo         título del ticket
 * @param prioridad      prioridad actual
 * @param fechaLimiteSla fecha límite de resolución que se pasó (UTC)
 * @param tecnico        técnico asignado; null si el ticket vence sin técnico
 * @param solicitante    quien levantó el ticket
 */
public record TicketSlaVencidoEvent(
        Long ticketId,
        String folio,
        String titulo,
        Prioridad prioridad,
        Instant fechaLimiteSla,
        ParticipanteTicket tecnico,
        ParticipanteTicket solicitante) {
}
