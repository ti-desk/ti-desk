package mx.edu.tidesk.ti_desk.notificacion;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import mx.edu.tidesk.ti_desk.sla.TicketSlaVencidoEvent;
import mx.edu.tidesk.ti_desk.ticket.EstadoTicket;
import mx.edu.tidesk.ti_desk.ticket.Prioridad;
import mx.edu.tidesk.ti_desk.ticket.evento.ParticipanteTicket;
import mx.edu.tidesk.ti_desk.ticket.evento.TicketAsignadoEvent;
import mx.edu.tidesk.ti_desk.ticket.evento.TicketEstadoCambiadoEvent;
import org.junit.jupiter.api.Test;

/**
 * RF-12: texto de los correos. Las fechas se guardan en UTC y se muestran en hora de
 * America/Mexico_City (UTC-6 en diciembre).
 */
class PlantillasCorreoTest {

    private static final Instant FECHA = Instant.parse("2026-12-10T18:30:00Z");
    private static final ParticipanteTicket ANA = new ParticipanteTicket(1L, "Ana", "ana@unistmo.edu.mx");
    private static final ParticipanteTicket LUIS = new ParticipanteTicket(2L, "Luis", "luis@unistmo.edu.mx");

    private final PlantillasCorreo plantillas = new PlantillasCorreo();

    @Test
    void estadoCambiadoVaAlSolicitanteConEstadosLegibles() {
        TicketEstadoCambiadoEvent evento = new TicketEstadoCambiadoEvent(10L, "TID-2026-00010",
                "Proyector sin imagen", EstadoTicket.ASIGNADO, EstadoTicket.EN_PROCESO,
                "Ya estoy revisando el equipo", 2L, ANA, LUIS, FECHA);

        Correo correo = plantillas.estadoCambiado(evento);

        assertThat(correo.destinatario()).isEqualTo("ana@unistmo.edu.mx");
        assertThat(correo.asunto()).isEqualTo("[TI-Desk] TID-2026-00010: ahora está En proceso");
        assertThat(correo.cuerpo())
                .startsWith("Hola Ana,")
                .contains("Proyector sin imagen")
                .contains("Estado anterior: Asignado")
                .contains("Estado nuevo: En proceso")
                .contains("Motivo: Ya estoy revisando el equipo")
                .contains("Técnico asignado: Luis")
                .contains("Fecha del cambio: 10/12/2026 12:30");
    }

    @Test
    void estadoCambiadoOmiteMotivoYTecnicoCuandoNoHay() {
        TicketEstadoCambiadoEvent evento = new TicketEstadoCambiadoEvent(10L, "TID-2026-00010",
                "Proyector sin imagen", EstadoTicket.ABIERTO, EstadoTicket.CANCELADO,
                "  ", 1L, ANA, null, FECHA);

        Correo correo = plantillas.estadoCambiado(evento);

        assertThat(correo.cuerpo()).doesNotContain("Motivo:").doesNotContain("Técnico asignado:");
    }

    @Test
    void asignacionVaAlTecnicoConPrioridadYFechaLimite() {
        TicketAsignadoEvent evento = new TicketAsignadoEvent(10L, "TID-2026-00010",
                "Proyector sin imagen", Prioridad.ALTA, FECHA, LUIS, false, null, 3L, FECHA);

        Correo correo = plantillas.ticketAsignado(evento);

        assertThat(correo.destinatario()).isEqualTo("luis@unistmo.edu.mx");
        assertThat(correo.asunto()).isEqualTo("[TI-Desk] Te asignaron el ticket TID-2026-00010");
        assertThat(correo.cuerpo())
                .startsWith("Hola Luis,")
                .contains("Te asignaron el ticket TID-2026-00010 (Proyector sin imagen)")
                .contains("Prioridad: Alta")
                .contains("Fecha límite de resolución: 10/12/2026 12:30")
                .doesNotContain("Motivo:");
    }

    @Test
    void reasignacionLoDiceYIncluyeElMotivo() {
        TicketAsignadoEvent evento = new TicketAsignadoEvent(10L, "TID-2026-00010",
                "Proyector sin imagen", Prioridad.CRITICA, FECHA, LUIS, true,
                "Ana de redes está de vacaciones", 3L, FECHA);

        Correo correo = plantillas.ticketAsignado(evento);

        assertThat(correo.asunto()).contains("Te reasignaron el ticket");
        assertThat(correo.cuerpo())
                .contains("Prioridad: Crítica")
                .contains("Motivo: Ana de redes está de vacaciones");
    }

    @Test
    void slaVencidoVaAlTecnicoYNombraAlSolicitante() {
        TicketSlaVencidoEvent evento = new TicketSlaVencidoEvent(10L, "TID-2026-00010",
                "Proyector sin imagen", Prioridad.MEDIA, FECHA, LUIS, ANA);

        Correo correo = plantillas.slaVencido(evento);

        assertThat(correo.destinatario()).isEqualTo("luis@unistmo.edu.mx");
        assertThat(correo.asunto()).isEqualTo("[TI-Desk] SLA vencido: TID-2026-00010");
        assertThat(correo.cuerpo())
                .contains("ya venció su SLA")
                .contains("Prioridad: Media")
                .contains("Fecha límite que se pasó: 10/12/2026 12:30")
                .contains("Solicitante: Ana");
    }

    @Test
    void todosLosCorreosAvisanQueNoSeResponda() {
        TicketSlaVencidoEvent evento = new TicketSlaVencidoEvent(10L, "TID-2026-00010",
                "Proyector sin imagen", Prioridad.BAJA, FECHA, LUIS, null);

        assertThat(plantillas.slaVencido(evento).cuerpo())
                .doesNotContain("Solicitante:")
                .contains("no respondas a este correo");
    }
}
