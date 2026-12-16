package mx.edu.tidesk.ti_desk.ticket.indicadores;

import mx.edu.tidesk.ti_desk.ticket.Prioridad;

/**
 * Cumplimiento de SLA de una prioridad: de los tickets resueltos, cuántos se resolvieron
 * antes de su fecha límite.
 *
 * @param prioridad   prioridad del ticket
 * @param resueltos   tickets resueltos (RESUELTO o CERRADO) creados en el rango
 * @param dentroDeSla los que se resolvieron en o antes de su fecha límite
 * @param porcentaje  dentroDeSla / resueltos × 100, con 1 decimal; null si no hay resueltos
 */
public record CumplimientoSla(
        Prioridad prioridad,
        long resueltos,
        long dentroDeSla,
        Double porcentaje) {
}
