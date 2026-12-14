package mx.edu.tidesk.ti_desk.ticket.indicadores;

/**
 * Conteos y tiempo promedio de resolución de los tickets creados en un rango.
 *
 * @param total                         tickets creados en el rango (cualquier estado)
 * @param abiertos                      los que siguen sin resolver: ABIERTO, ASIGNADO,
 *                                      EN_PROCESO o EN_ESPERA
 * @param vencidos                      abiertos con el SLA vencido (bandera sla_vencido)
 * @param resueltos                     los que tienen fecha de resolución (RESUELTO o CERRADO)
 * @param tiempoPromedioResolucionHoras promedio de (resuelto_en - creado_en) en horas,
 *                                      con 2 decimales; null si no hay resueltos
 */
public record ResumenTickets(
        long total,
        long abiertos,
        long vencidos,
        long resueltos,
        Double tiempoPromedioResolucionHoras) {
}
