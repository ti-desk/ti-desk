package mx.edu.tidesk.ti_desk.ticket;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import mx.edu.tidesk.ti_desk.ticket.dto.FiltroTickets;
import mx.edu.tidesk.ti_desk.usuario.Rol;
import org.springframework.data.jpa.domain.Specification;

/**
 * Consultas dinámicas de tickets: visibilidad por rol + filtros opcionales.
 *
 * <p>Sprint 5 (TID-56): los filtros por técnico y solicitante usan directamente la llave
 * foránea (ticket.tecnico_id, ticket.solicitante_id), sin JOIN a usuario. El JOIN no aportaba
 * nada (la respuesta solo usa los ids) y se repetía en la consulta de la página y en el count.
 */
public final class TicketSpecifications {

    private TicketSpecifications() {
    }

    /**
     * USUARIO: solo los tickets que él creó.
     * TECNICO: los asignados a él y los que no tienen técnico.
     * ADMIN: todos.
     */
    public static Specification<Ticket> visiblesPara(FiltroTickets filtro, Long usuarioId, Rol rol) {
        return (root, query, cb) -> {
            List<Predicate> condiciones = new ArrayList<>();
            Path<Long> tecnicoId = root.get("tecnico").get("id");

            switch (rol) {
                case USUARIO -> condiciones.add(cb.equal(root.get("solicitante").get("id"), usuarioId));
                case TECNICO -> condiciones.add(cb.or(
                        cb.isNull(root.get("tecnico")),
                        cb.equal(tecnicoId, usuarioId)));
                case ADMIN -> {
                    // sin restricción
                }
            }

            if (filtro.estado() != null) {
                condiciones.add(cb.equal(root.get("estado"), filtro.estado()));
            }
            if (filtro.prioridad() != null) {
                condiciones.add(cb.equal(root.get("prioridad"), filtro.prioridad()));
            }
            if (filtro.tecnicoId() != null) {
                condiciones.add(cb.equal(tecnicoId, filtro.tecnicoId()));
            }
            if (filtro.vencido() != null) {
                condiciones.add(cb.equal(root.get("slaVencido"), filtro.vencido()));
            }
            return cb.and(condiciones.toArray(Predicate[]::new));
        };
    }
}
