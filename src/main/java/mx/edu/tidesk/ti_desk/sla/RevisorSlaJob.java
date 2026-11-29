package mx.edu.tidesk.ti_desk.sla;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import mx.edu.tidesk.ti_desk.ticket.EstadoTicket;
import mx.edu.tidesk.ti_desk.ticket.Ticket;
import mx.edu.tidesk.ti_desk.ticket.TicketRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * RF-11: revisa cada 5 minutos los tickets abiertos y marca sla_vencido en los que ya
 * pasaron su fecha límite y sla_en_riesgo en los que ya consumieron el 80 % del plazo.
 *
 * <p>Las reglas son las de {@link CalculadoraSla}. El revisor solo activa las marcas; quitarlas
 * al cambiar la prioridad le toca a RF-10. Si alguien modifica un ticket al mismo tiempo, ese
 * ticket se salta y se revisa en la siguiente corrida.
 */
@Component
@ConditionalOnProperty(name = "tidesk.sla.revisor.activo", havingValue = "true", matchIfMissing = true)
public class RevisorSlaJob {

    private static final Logger LOG = LoggerFactory.getLogger(RevisorSlaJob.class);

    /** Mismos estados finales que usa CalculadoraSla para no marcar tickets terminados. */
    private static final Set<EstadoTicket> ESTADOS_FINALES =
            EnumSet.of(EstadoTicket.RESUELTO, EstadoTicket.CERRADO, EstadoTicket.CANCELADO);

    private final TicketRepository tickets;
    private final CalculadoraSla calculadora;

    public RevisorSlaJob(TicketRepository tickets, CalculadoraSla calculadora) {
        this.tickets = tickets;
        this.calculadora = calculadora;
    }

    /**
     * Corre cada 5 minutos (PT5M), contados desde que termina la corrida anterior, para que
     * dos corridas nunca se encimen. El intervalo se puede cambiar con tidesk.sla.revisor.intervalo.
     */
    @Scheduled(fixedDelayString = "${tidesk.sla.revisor.intervalo:PT5M}",
            initialDelayString = "${tidesk.sla.revisor.retraso-inicial:PT1M}")
    public void revisar() {
        int actualizados = revisarTickets();
        if (actualizados > 0) {
            LOG.info("Revisión de SLA: {} ticket(s) actualizado(s)", actualizados);
        }
    }

    /**
     * Revisa los tickets pendientes y devuelve cuántos cambiaron de marca.
     */
    public int revisarTickets() {
        List<Ticket> pendientes = tickets.findPendientesDeRevisionSla(ESTADOS_FINALES);
        int actualizados = 0;
        for (Ticket ticket : pendientes) {
            if (aplicarMarcas(ticket) && guardar(ticket)) {
                actualizados++;
            }
        }
        return actualizados;
    }

    /** Pone las marcas que correspondan y dice si el ticket cambió. */
    private boolean aplicarMarcas(Ticket ticket) {
        boolean vencido = calculadora.estaVencido(ticket.getFechaLimiteSla(), ticket.getEstado());
        if (vencido) {
            ticket.setSlaVencido(true);
            ticket.setSlaEnRiesgo(false);
            return true;
        }
        boolean enRiesgo = calculadora.estaEnRiesgo(
                ticket.getCreadoEn(), ticket.getFechaLimiteSla(), ticket.getEstado());
        if (enRiesgo && !ticket.isSlaEnRiesgo()) {
            ticket.setSlaEnRiesgo(true);
            return true;
        }
        return false;
    }

    private boolean guardar(Ticket ticket) {
        try {
            // saveAndFlush: si otro usuario cambió el ticket, el @Version falla aquí.
            tickets.saveAndFlush(ticket);
            return true;
        } catch (ObjectOptimisticLockingFailureException e) {
            LOG.warn("El ticket {} cambió mientras se revisaba; se revisa en la siguiente corrida",
                    ticket.getFolio());
            return false;
        } catch (RuntimeException e) {
            LOG.error("No se pudo actualizar el SLA del ticket {}", ticket.getFolio(), e);
            return false;
        }
    }
}
