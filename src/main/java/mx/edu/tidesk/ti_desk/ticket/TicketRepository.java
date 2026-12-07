package mx.edu.tidesk.ti_desk.ticket;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TicketRepository
        extends JpaRepository<Ticket, Long>, JpaSpecificationExecutor<Ticket> {

    /**
     * Tickets que el revisor de SLA todavía tiene que revisar: no están vencidos y su
     * estado no es final (RESUELTO, CERRADO o CANCELADO).
     */
    @Query("select t from Ticket t where t.slaVencido = false and t.estado not in :finales")
    List<Ticket> findPendientesDeRevisionSla(@Param("finales") Collection<EstadoTicket> finales);

    /**
     * IDs de tickets en estado RESUELTO cuya fecha límite de SLA ya venció.
     * Usado por el job de cierre automático.
     */
    @Query("select t.id from Ticket t where t.estado = 'RESUELTO' and t.fechaLimiteSla < :fecha")
    List<Long> findIdsEnEstadoResueltosHasta(@Param("fecha") Instant fecha);
}