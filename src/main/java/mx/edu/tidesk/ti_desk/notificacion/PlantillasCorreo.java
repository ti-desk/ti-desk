package mx.edu.tidesk.ti_desk.notificacion;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import mx.edu.tidesk.ti_desk.sla.TicketSlaVencidoEvent;
import mx.edu.tidesk.ti_desk.ticket.Prioridad;
import mx.edu.tidesk.ti_desk.ticket.evento.ParticipanteTicket;
import mx.edu.tidesk.ti_desk.ticket.evento.TicketAsignadoEvent;
import mx.edu.tidesk.ti_desk.ticket.evento.TicketEstadoCambiadoEvent;
import org.springframework.stereotype.Component;

/**
 * Redacta los correos de RF-12. Solo arma texto: no envía nada ni decide a quién avisar,
 * eso le toca a {@link NotificacionListener}. Las fechas se muestran en hora de la zona
 * del campus, aunque en la base se guarden en UTC.
 */
@Component
public class PlantillasCorreo {

    private static final ZoneId ZONA = ZoneId.of("America/Mexico_City");
    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.forLanguageTag("es-MX"));

    /** Correo al solicitante porque su ticket cambió de estado. */
    public Correo estadoCambiado(TicketEstadoCambiadoEvent evento) {
        ParticipanteTicket solicitante = evento.solicitante();
        StringBuilder cuerpo = new StringBuilder()
                .append(saludo(solicitante))
                .append("El estado de tu ticket ").append(evento.folio())
                .append(" (").append(evento.titulo()).append(") cambió.\n\n")
                .append("Estado anterior: ").append(etiqueta(evento.estadoAnterior())).append('\n')
                .append("Estado nuevo: ").append(etiqueta(evento.estadoNuevo())).append('\n');
        if (hayTexto(evento.motivo())) {
            cuerpo.append("Motivo: ").append(evento.motivo().strip()).append('\n');
        }
        if (evento.tecnico() != null) {
            cuerpo.append("Técnico asignado: ").append(evento.tecnico().nombre()).append('\n');
        }
        cuerpo.append("Fecha del cambio: ").append(fecha(evento.fecha())).append('\n')
                .append(despedida());
        return new Correo(solicitante.email(),
                "[TI-Desk] " + evento.folio() + ": ahora está " + etiqueta(evento.estadoNuevo()),
                cuerpo.toString());
    }

    /** Correo al técnico porque se le asignó un ticket (o se lo reasignaron). */
    public Correo ticketAsignado(TicketAsignadoEvent evento) {
        ParticipanteTicket tecnico = evento.tecnico();
        String accion = evento.reasignacion() ? "Te reasignaron" : "Te asignaron";
        StringBuilder cuerpo = new StringBuilder()
                .append(saludo(tecnico))
                .append(accion).append(" el ticket ")
                .append(evento.folio()).append(" (").append(evento.titulo()).append(").\n\n")
                .append("Prioridad: ").append(etiqueta(evento.prioridad())).append('\n')
                .append("Fecha límite de resolución: ").append(fecha(evento.fechaLimiteSla()))
                .append('\n');
        if (hayTexto(evento.motivo())) {
            cuerpo.append("Motivo: ").append(evento.motivo().strip()).append('\n');
        }
        cuerpo.append(despedida());
        return new Correo(tecnico.email(),
                "[TI-Desk] " + accion + " el ticket " + evento.folio(),
                cuerpo.toString());
    }

    /** Correo al técnico porque su ticket pasó la fecha límite del SLA. */
    public Correo slaVencido(TicketSlaVencidoEvent evento) {
        ParticipanteTicket tecnico = evento.tecnico();
        StringBuilder cuerpo = new StringBuilder()
                .append(saludo(tecnico))
                .append("El ticket ").append(evento.folio()).append(" (").append(evento.titulo())
                .append(") ya venció su SLA.\n\n")
                .append("Prioridad: ").append(etiqueta(evento.prioridad())).append('\n')
                .append("Fecha límite que se pasó: ").append(fecha(evento.fechaLimiteSla()))
                .append('\n');
        if (evento.solicitante() != null) {
            cuerpo.append("Solicitante: ").append(evento.solicitante().nombre()).append('\n');
        }
        cuerpo.append("\nPor favor atiéndelo lo antes posible o avisa al administrador ")
                .append("si necesitas ayuda.\n")
                .append(despedida());
        return new Correo(tecnico.email(),
                "[TI-Desk] SLA vencido: " + evento.folio(), cuerpo.toString());
    }

    /** "EN_PROCESO" se muestra como "En proceso" y "CRITICA" como "Crítica". */
    static String etiqueta(Enum<?> valor) {
        if (valor == Prioridad.CRITICA) {
            return "Crítica";
        }
        String texto = valor.name().replace('_', ' ').toLowerCase(Locale.ROOT);
        return texto.substring(0, 1).toUpperCase(Locale.ROOT) + texto.substring(1);
    }

    static String fecha(Instant instante) {
        return FORMATO_FECHA.format(instante.atZone(ZONA));
    }

    private static String saludo(ParticipanteTicket persona) {
        return "Hola " + persona.nombre() + ",\n\n";
    }

    private static String despedida() {
        return "\nEste mensaje lo envía TI-Desk automáticamente; no respondas a este correo.\n";
    }

    private static boolean hayTexto(String texto) {
        return texto != null && !texto.isBlank();
    }
}
