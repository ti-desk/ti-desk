package mx.edu.tidesk.ti_desk.ticket.dto;

import jakarta.validation.constraints.NotNull;
import mx.edu.tidesk.ti_desk.ticket.Prioridad;

/**
 * Datos para cambiar la prioridad de un ticket (RF-10).
 */
public record CambiarPrioridadRequest(

        @NotNull(message = "La prioridad es obligatoria")
        Prioridad prioridad) {
}
