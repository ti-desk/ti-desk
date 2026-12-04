package mx.edu.tidesk.ti_desk.ticket.indicadores;

import java.time.Instant;
import java.util.List;

import mx.edu.tidesk.ti_desk.ticket.Ticket;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Consultas agregadas para los indicadores del dashboard (RF-15). Todas filtran por
 * {@code creado_en} en el rango [desde, hasta) y usan el índice ix_ticket_creado_en (V5).
 * Cada método es una sola consulta: no se cargan entidades, así que no hay N+1.
 */
public interface IndicadoresTicketRepository extends Repository<Ticket, Long> {

    /** Conteos y tiempo promedio de resolución en horas (sin redondear). */
    @Query(value = """
            select count(*) as "total",
                   count(*) filter (where t.estado in
                       ('ABIERTO', 'ASIGNADO', 'EN_PROCESO', 'EN_ESPERA')) as "abiertos",
                   count(*) filter (where t.estado in
                       ('ABIERTO', 'ASIGNADO', 'EN_PROCESO', 'EN_ESPERA')
                       and t.sla_vencido) as "vencidos",
                   count(*) filter (where t.resuelto_en is not null) as "resueltos",
                   cast(avg(extract(epoch from (t.resuelto_en - t.creado_en)))
                       filter (where t.resuelto_en is not null) / 3600.0
                       as double precision) as "promedioHoras"
              from ticket t
             where t.creado_en >= :desde and t.creado_en < :hasta
            """, nativeQuery = true)
    FilaResumen resumen(@Param("desde") Instant desde, @Param("hasta") Instant hasta);

    /** Resueltos y resueltos a tiempo por prioridad; solo trae las prioridades con resueltos. */
    @Query(value = """
            select t.prioridad as "prioridad",
                   count(*) as "resueltos",
                   count(*) filter (where t.resuelto_en <= t.fecha_limite_sla) as "dentroDeSla"
              from ticket t
             where t.creado_en >= :desde and t.creado_en < :hasta
               and t.resuelto_en is not null
             group by t.prioridad
            """, nativeQuery = true)
    List<FilaCumplimiento> cumplimientoPorPrioridad(@Param("desde") Instant desde,
                                                    @Param("hasta") Instant hasta);

    /**
     * Activos con más tickets en el rango, sin contar los cancelados. Empates: por etiqueta.
     * Trae los datos del activo en la misma consulta (join), sin una consulta por activo.
     */
    @Query(value = """
            select a.id as "activoId",
                   a.etiqueta_inventario as "etiquetaInventario",
                   a.tipo as "tipo",
                   a.marca as "marca",
                   a.modelo as "modelo",
                   a.ubicacion as "ubicacion",
                   count(*) as "tickets"
              from ticket t
              join activo a on a.id = t.activo_id
             where t.creado_en >= :desde and t.creado_en < :hasta
               and t.estado <> 'CANCELADO'
             group by a.id
             order by count(*) desc, a.etiqueta_inventario
             limit :limite
            """, nativeQuery = true)
    List<FilaActivo> activosConMasFallas(@Param("desde") Instant desde,
                                         @Param("hasta") Instant hasta,
                                         @Param("limite") int limite);

    /** Renglón de {@link #resumen}. */
    interface FilaResumen {
        Long getTotal();

        Long getAbiertos();

        Long getVencidos();

        Long getResueltos();

        Double getPromedioHoras();
    }

    /** Renglón de {@link #cumplimientoPorPrioridad}. */
    interface FilaCumplimiento {
        String getPrioridad();

        Long getResueltos();

        Long getDentroDeSla();
    }

    /** Renglón de {@link #activosConMasFallas}. */
    interface FilaActivo {
        Long getActivoId();

        String getEtiquetaInventario();

        String getTipo();

        String getMarca();

        String getModelo();

        String getUbicacion();

        Long getTickets();
    }
}
