package mx.edu.tidesk.ti_desk.ticket.evento;

import java.time.Instant;

import mx.edu.tidesk.ti_desk.ticket.EstadoTicket;

/**
 * Se publica cada vez que un ticket cambia de estado (RF-08), incluida la asignación
 * (ABIERTO → ASIGNADO) y los cambios que hace el sistema, como el cierre automático (RF-09).
 * Lo usa RF-12 para avisar al solicitante.
 *
 * @param ticketId       id del ticket
 * @param folio          folio TID-AAAA-NNNNN
 * @param titulo         título del ticket
 * @param estadoAnterior estado antes del cambio
 * @param estadoNuevo    estado después del cambio
 * @param motivo         motivo escrito por quien hizo el cambio; puede ser null
 * @param autorId        id de quien hizo el cambio; null si lo hizo el sistema
 * @param solicitante    quien levantó el ticket
 * @param tecnico        técnico asignado; null si aún no tiene
 * @param fecha          momento del cambio (UTC)
 */
public record TicketEstadoCambiadoEvent(
        Long ticketId,
        String folio,
        String titulo,
        EstadoTicket estadoAnterior,
        EstadoTicket estadoNuevo,
        String motivo,
        Long autorId,
        ParticipanteTicket solicitante,
        ParticipanteTicket tecnico,
        Instant fecha) {
}
