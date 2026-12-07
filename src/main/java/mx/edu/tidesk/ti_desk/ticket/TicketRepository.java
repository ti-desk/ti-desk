package mx.edu.tidesk.ti_desk.ticket;

import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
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
     * Historial de tickets asociados a un activo, paginado.
     */
    @EntityGraph(attributePaths = {"solicitante", "tecnico"})
    Page<Ticket> findByActivoId(Long activoId, Pageable pageable);
}