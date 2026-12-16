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
     * estado no es final (RESUELTO, CERRADO o CANCELADO). Trae también al solicitante y al
     * técnico, porque RF-12 necesita su correo fuera de la transacción.
     */
    @Query("select t from Ticket t left join fetch t.solicitante left join fetch t.tecnico "
            + "where t.slaVencido = false and t.estado not in :finales")
    List<Ticket> findPendientesDeRevisionSla(@Param("finales") Collection<EstadoTicket> finales);

    /**
     * Ids de los tickets que siguen en el estado dado y se resolvieron en {@code limite} o
     * antes, del más antiguo al más reciente. Los usa el cierre automático (RF-09).
     */
    @Query("select t.id from Ticket t where t.estado = :estado and t.resueltoEn <= :limite "
            + "order by t.resueltoEn")
    List<Long> findIdsEnEstadoResueltosHasta(@Param("estado") EstadoTicket estado,
                                             @Param("limite") Instant limite);

            /**
     * Historial de tickets vinculados a un activo (RF-14), en orden cronológico ascendente.
     */
        List<Ticket> findByActivo_IdOrderByCreadoEnDesc(Long activoId);
}
