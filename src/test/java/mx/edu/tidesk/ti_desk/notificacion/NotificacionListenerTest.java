package mx.edu.tidesk.ti_desk.notificacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Instant;

import mx.edu.tidesk.ti_desk.sla.TicketSlaVencidoEvent;
import mx.edu.tidesk.ti_desk.ticket.EstadoTicket;
import mx.edu.tidesk.ti_desk.ticket.Prioridad;
import mx.edu.tidesk.ti_desk.ticket.evento.ParticipanteTicket;
import mx.edu.tidesk.ti_desk.ticket.evento.TicketAsignadoEvent;
import mx.edu.tidesk.ti_desk.ticket.evento.TicketEstadoCambiadoEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * RF-12: a quién se avisa y a quién no. El envío real contra Mailpit se prueba aparte.
 */
class NotificacionListenerTest {

    private static final Instant FECHA = Instant.parse("2026-12-10T18:30:00Z");
    private static final String REMITENTE = "no-reply@tidesk.test";
    private static final ParticipanteTicket ANA = new ParticipanteTicket(1L, "Ana", "ana@unistmo.edu.mx");
    private static final ParticipanteTicket LUIS = new ParticipanteTicket(2L, "Luis", "luis@unistmo.edu.mx");

    private JavaMailSender correo;
    private NotificacionListener listener;

    @BeforeEach
    void preparar() {
        correo = mock(JavaMailSender.class);
        listener = new NotificacionListener(correo, new PlantillasCorreo(), REMITENTE);
    }

    @Test
    void cambioDeEstadoLeLlegaAlSolicitante() {
        listener.alCambiarEstado(cambio(ANA, 2L));

        SimpleMailMessage enviado = correoEnviado();
        assertThat(enviado.getTo()).containsExactly("ana@unistmo.edu.mx");
        assertThat(enviado.getFrom()).isEqualTo(REMITENTE);
        assertThat(enviado.getSubject()).contains("TID-2026-00010");
        assertThat(enviado.getText()).contains("Estado nuevo: En proceso");
    }

    @Test
    void cambioHechoPorElSistemaTambienSeAvisa() {
        listener.alCambiarEstado(cambio(ANA, null));

        verify(correo).send(any(SimpleMailMessage.class));
    }

    @Test
    void siElSolicitanteHizoElCambioNoSeLeAvisa() {
        listener.alCambiarEstado(cambio(ANA, 1L));

        verify(correo, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void sinCorreoDelSolicitanteNoSeEnviaNada() {
        listener.alCambiarEstado(cambio(new ParticipanteTicket(1L, "Ana", " "), 2L));
        listener.alCambiarEstado(cambio(null, 2L));

        verify(correo, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void asignacionLeLlegaAlTecnico() {
        listener.alAsignar(asignacion(LUIS, 3L));

        SimpleMailMessage enviado = correoEnviado();
        assertThat(enviado.getTo()).containsExactly("luis@unistmo.edu.mx");
        assertThat(enviado.getSubject()).contains("Te asignaron");
    }

    @Test
    void siElTecnicoSeAutoasignaNoRecibeCorreo() {
        listener.alAsignar(asignacion(LUIS, 2L));

        verify(correo, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void slaVencidoLeLlegaAlTecnico() {
        listener.alVencerSla(new TicketSlaVencidoEvent(10L, "TID-2026-00010",
                "Proyector sin imagen", Prioridad.ALTA, FECHA, LUIS, ANA));

        SimpleMailMessage enviado = correoEnviado();
        assertThat(enviado.getTo()).containsExactly("luis@unistmo.edu.mx");
        assertThat(enviado.getSubject()).startsWith("[TI-Desk] SLA vencido");
    }

    @Test
    void slaVencidoSinTecnicoNoEnviaNada() {
        listener.alVencerSla(new TicketSlaVencidoEvent(10L, "TID-2026-00010",
                "Proyector sin imagen", Prioridad.ALTA, FECHA, null, ANA));

        verify(correo, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void siFallaElServidorDeCorreoNoSePropagaElError() {
        doThrow(new MailSendException("SMTP caído")).when(correo).send(any(SimpleMailMessage.class));

        assertThatCode(() -> listener.alCambiarEstado(cambio(ANA, 2L))).doesNotThrowAnyException();
    }

    @Test
    void losTresMetodosEscuchanDespuesDelCommitYTambienSinTransaccion() throws NoSuchMethodException {
        var metodos = new java.lang.reflect.Method[] {
            NotificacionListener.class.getMethod("alCambiarEstado", TicketEstadoCambiadoEvent.class),
            NotificacionListener.class.getMethod("alAsignar", TicketAsignadoEvent.class),
            NotificacionListener.class.getMethod("alVencerSla", TicketSlaVencidoEvent.class)
        };
        for (var metodo : metodos) {
            TransactionalEventListener anotacion = metodo.getAnnotation(TransactionalEventListener.class);
            assertThat(anotacion).as(metodo.getName()).isNotNull();
            assertThat(anotacion.fallbackExecution()).as(metodo.getName()).isTrue();
        }
    }

    private SimpleMailMessage correoEnviado() {
        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(correo).send(captor.capture());
        return captor.getValue();
    }

    private static TicketEstadoCambiadoEvent cambio(ParticipanteTicket solicitante, Long autorId) {
        return new TicketEstadoCambiadoEvent(10L, "TID-2026-00010", "Proyector sin imagen",
                EstadoTicket.ASIGNADO, EstadoTicket.EN_PROCESO, null, autorId, solicitante, LUIS, FECHA);
    }

    private static TicketAsignadoEvent asignacion(ParticipanteTicket tecnico, Long autorId) {
        return new TicketAsignadoEvent(10L, "TID-2026-00010", "Proyector sin imagen",
                Prioridad.ALTA, FECHA, tecnico, false, null, autorId, FECHA);
    }
}
