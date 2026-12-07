package mx.edu.tidesk.ti_desk.ticket;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * RF-09: cierra solo los tickets que llevan 5 días en RESUELTO sin que el solicitante los
 * reabra ni los cierre.
 *
 * <p>El cierre usa la misma {@link MaquinaEstadosTicket} que el cambio manual, así que deja su
 * renglón en historial_estado (sin usuario: lo hace el sistema), pone cerrado_en y publica el
 * evento que el módulo de notificaciones (RF-12) convierte en el correo al solicitante.
 * Si el solicitante reabre el ticket, resuelto_en vuelve a null y el plazo ya no corre.
 *
 * <p>Cada ticket se cierra en su propia transacción: si uno falla o lo modifica otro usuario
 * al mismo tiempo, se salta y se reintenta en la siguiente corrida sin afectar a los demás.
 */
@Component
@ConditionalOnProperty(name = "tidesk.cierre-automatico.activo", havingValue = "true",
        matchIfMissing = true)
public class CierreAutomaticoJob {

    private static final Logger LOG = LoggerFactory.getLogger(CierreAutomaticoJob.class);

    private final TicketRepository tickets;
    private final MaquinaEstadosTicket maquina;
    private final TransactionTemplate transaccion;
    private final Clock clock;
    private final Duration plazo;

    public CierreAutomaticoJob(TicketRepository tickets, MaquinaEstadosTicket maquina,
                               PlatformTransactionManager transacciones, Clock clock,
                               @Value("${tidesk.cierre-automatico.plazo:P5D}") Duration plazo) {
        this.tickets = tickets;
        this.maquina = maquina;
        this.transaccion = new TransactionTemplate(transacciones);
        this.clock = clock;
        this.plazo = plazo;
    }

    /**
     * Corre cada hora (PT1H), contada desde que termina la corrida anterior. Se puede cambiar
     * con tidesk.cierre-automatico.intervalo; el plazo, con tidesk.cierre-automatico.plazo.
     */
    @Scheduled(fixedDelayString = "${tidesk.cierre-automatico.intervalo:PT1H}",
            initialDelayString = "${tidesk.cierre-automatico.retraso-inicial:PT2M}")
    public void cerrar() {
        int cerrados = cerrarVencidos();
        if (cerrados > 0) {
            LOG.info("Cierre automático: {} ticket(s) cerrado(s)", cerrados);
        }
    }

    /**
     * Cierra los tickets resueltos hace {@code plazo} o más y devuelve cuántos cerró.
     */
    public int cerrarVencidos() {
        Instant limite = Instant.now(clock).minus(plazo);
        List<Long> ids = tickets.findIdsEnEstadoResueltosHasta(EstadoTicket.RESUELTO, limite);
        int cerrados = 0;
        for (Long id : ids) {
            if (cerrarUno(id, limite)) {
                cerrados++;
            }
        }
        return cerrados;
    }

    private boolean cerrarUno(Long id, Instant limite) {
        try {
            return Boolean.TRUE.equals(transaccion.execute(estado -> {
                Ticket ticket = tickets.findById(id).orElse(null);
                // Se vuelve a comprobar dentro de la transacción: pudo reabrirse o cerrarse
                // desde que se leyó la lista.
                if (ticket == null || ticket.getEstado() != EstadoTicket.RESUELTO
                        || ticket.getResueltoEn() == null
                        || ticket.getResueltoEn().isAfter(limite)) {
                    return false;
                }
                maquina.cambiar(ticket, EstadoTicket.CERRADO, null, motivo());
                tickets.saveAndFlush(ticket);
                return true;
            }));
        } catch (ObjectOptimisticLockingFailureException e) {
            LOG.warn("El ticket {} cambió mientras se cerraba; se revisa en la siguiente corrida", id);
            return false;
        } catch (RuntimeException e) {
            LOG.error("No se pudo cerrar automáticamente el ticket {}", id, e);
            return false;
        }
    }

    private String motivo() {
        return "Cierre automático: el ticket llevaba " + describir(plazo)
                + " resuelto sin respuesta del solicitante";
    }

    private static String describir(Duration duracion) {
        long horas = duracion.toHours();
        if (horas % 24 == 0) {
            long dias = horas / 24;
            return dias + (dias == 1 ? " día" : " días");
        }
        return horas + (horas == 1 ? " hora" : " horas");
    }
}
