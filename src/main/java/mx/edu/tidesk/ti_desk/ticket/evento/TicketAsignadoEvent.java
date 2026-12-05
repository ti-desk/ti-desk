package mx.edu.tidesk.ti_desk.ticket.evento;

import java.time.Instant;

import mx.edu.tidesk.ti_desk.ticket.Prioridad;

/**
 * Se publica cuando un ticket se asigna a un técnico (RF-06), ya sea la primera vez
 * (ABIERTO → ASIGNADO) o porque un ADMIN lo reasigna. Lo usa RF-12 para avisar al técnico.
 *
 * @param ticketId       id del ticket
 * @param folio          folio TID-AAAA-NNNNN
 * @param titulo         título del ticket
 * @param prioridad      prioridad actual
 * @param fechaLimiteSla fecha límite de resolución (UTC)
 * @param tecnico        técnico que recibe el ticket
 * @param reasignacion   true si el ticket ya tenía técnico y un ADMIN lo cambió
 * @param motivo         motivo de la asignación; puede ser null
 * @param autorId        id de quien asignó (el mismo técnico si se autoasignó)
 * @param fecha          momento de la asignación (UTC)
 */
public record TicketAsignadoEvent(
        Long ticketId,
        String folio,
        String titulo,
        Prioridad prioridad,
        Instant fechaLimiteSla,
        ParticipanteTicket tecnico,
        boolean reasignacion,
        String motivo,
        Long autorId,
        Instant fecha) {
}
