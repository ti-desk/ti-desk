package mx.edu.tidesk.ti_desk.activo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import mx.edu.tidesk.ti_desk.activo.TipoActivo;

/**
 * Datos para dar de alta un activo (RF-13). El estado no se recibe:
 * todo activo nuevo empieza ACTIVO.
 */
public record ActivoRequest(

        @NotBlank(message = "La etiqueta de inventario es obligatoria")
        @Size(max = 40, message = "La etiqueta de inventario no puede pasar de 40 caracteres")
        String etiquetaInventario,

        @NotNull(message = "El tipo es obligatorio")
        TipoActivo tipo,

        @Size(max = 80, message = "La marca no puede pasar de 80 caracteres")
        String marca,

        @Size(max = 80, message = "El modelo no puede pasar de 80 caracteres")
        String modelo,

        @Size(max = 80, message = "El número de serie no puede pasar de 80 caracteres")
        String numeroSerie,

        @Size(max = 120, message = "La ubicación no puede pasar de 120 caracteres")
        String ubicacion,

        @PastOrPresent(message = "La fecha de adquisición no puede ser futura")
        LocalDate fechaAdquisicion,

        Long responsableId) {
}