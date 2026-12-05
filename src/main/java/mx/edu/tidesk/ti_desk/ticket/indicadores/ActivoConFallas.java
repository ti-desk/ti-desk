package mx.edu.tidesk.ti_desk.ticket.indicadores;

import mx.edu.tidesk.ti_desk.activo.TipoActivo;

/**
 * Un renglón del top de activos con más fallas.
 *
 * @param activoId           id del activo
 * @param etiquetaInventario etiqueta única de inventario
 * @param tipo               tipo de activo
 * @param marca              marca; puede ser null
 * @param modelo             modelo; puede ser null
 * @param ubicacion          ubicación; puede ser null
 * @param tickets            tickets reportados sobre el activo en el rango (sin los cancelados)
 */
public record ActivoConFallas(
        Long activoId,
        String etiquetaInventario,
        TipoActivo tipo,
        String marca,
        String modelo,
        String ubicacion,
        long tickets) {
}
