package mx.edu.tidesk.ti_desk.notificacion;

import java.util.Objects;

import mx.edu.tidesk.ti_desk.sla.TicketSlaVencidoEvent;
import mx.edu.tidesk.ti_desk.ticket.evento.ParticipanteTicket;
import mx.edu.tidesk.ti_desk.ticket.evento.TicketAsignadoEvent;
import mx.edu.tidesk.ti_desk.ticket.evento.TicketEstadoCambiadoEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * RF-12: manda los correos de notificación cuando el módulo de tickets (y el de SLA)
 * publican un evento. Solo conoce los eventos, no las entidades ni los servicios de tickets.
 *
 * <ul>
 *   <li>Cambio de estado: correo al solicitante.</li>
 *   <li>Asignación o reasignación: correo al técnico.</li>
 *   <li>SLA vencido: correo al técnico asignado.</li>
 * </ul>
 *
 * <p>Los correos salen hasta que la transacción termina bien (AFTER_COMMIT): si se revierte,
 * por ejemplo por el 409 del bloqueo optimista, no se avisa de algo que no pasó. El
 * {@code fallbackExecution} cubre al revisor de SLA, que publica sin transacción. Si el
 * servidor de correo falla, solo se registra en el log: nunca se deshace ni se tumba el
 * cambio del ticket por un correo que no salió.
 *
 * <p>No se avisa a quien hizo el cambio: si el solicitante cancela su propio ticket, o un
 * técnico se asigna a sí mismo, no recibe correo de su propia acción.
 */
@Component
@ConditionalOnProperty(name = "tidesk.correo.activo", havingValue = "true", matchIfMissing = true)
public class NotificacionListener {

    private static final Logger LOG = LoggerFactory.getLogger(NotificacionListener.class);

    private final JavaMailSender correo;
    private final PlantillasCorreo plantillas;
    private final String remitente;

    public NotificacionListener(JavaMailSender correo, PlantillasCorreo plantillas,
                                @Value("${tidesk.correo.remitente}") String remitente) {
        this.correo = correo;
        this.plantillas = plantillas;
        this.remitente = remitente;
    }

    /** Avisa al solicitante del cambio de estado de su ticket. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void alCambiarEstado(TicketEstadoCambiadoEvent evento) {
        if (!hayDestinatario(evento.solicitante(), evento.folio(), "solicitante")
                || esElAutor(evento.solicitante(), evento.autorId())) {
            return;
        }
        enviar(plantillas.estadoCambiado(evento), evento.folio());
    }

    /** Avisa al técnico de que le asignaron (o reasignaron) un ticket. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void alAsignar(TicketAsignadoEvent evento) {
        if (!hayDestinatario(evento.tecnico(), evento.folio(), "técnico")
                || esElAutor(evento.tecnico(), evento.autorId())) {
            return;
        }
        enviar(plantillas.ticketAsignado(evento), evento.folio());
    }

    /** Avisa al técnico asignado de que su ticket venció el SLA. */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void alVencerSla(TicketSlaVencidoEvent evento) {
        if (!hayDestinatario(evento.tecnico(), evento.folio(), "técnico")) {
            return;
        }
        enviar(plantillas.slaVencido(evento), evento.folio());
    }

    private void enviar(Correo mensaje, String folio) {
        SimpleMailMessage correoSimple = new SimpleMailMessage();
        correoSimple.setFrom(remitente);
        correoSimple.setTo(mensaje.destinatario());
        correoSimple.setSubject(mensaje.asunto());
        correoSimple.setText(mensaje.cuerpo());
        try {
            correo.send(correoSimple);
            LOG.info("Correo enviado por el ticket {}: {}", folio, mensaje.asunto());
        } catch (MailException e) {
            LOG.warn("No se pudo enviar el correo del ticket {} a {}", folio,
                    mensaje.destinatario(), e);
        }
    }

    private static boolean hayDestinatario(ParticipanteTicket persona, String folio, String rol) {
        if (persona == null || persona.email() == null || persona.email().isBlank()) {
            LOG.debug("El ticket {} no tiene {} con correo; no se envía notificación", folio, rol);
            return false;
        }
        return true;
    }

    private static boolean esElAutor(ParticipanteTicket persona, Long autorId) {
        return autorId != null && Objects.equals(persona.id(), autorId);
    }
}
