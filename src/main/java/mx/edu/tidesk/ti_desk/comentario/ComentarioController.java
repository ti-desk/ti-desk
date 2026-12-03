package mx.edu.tidesk.ti_desk.comentario;

import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import mx.edu.tidesk.ti_desk.comentario.dto.ComentarioResponse;
import mx.edu.tidesk.ti_desk.comentario.dto.CrearComentarioRequest;
import mx.edu.tidesk.ti_desk.usuario.UsuarioActual;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * API de comentarios de un ticket (RF-07). Solo usa servicios, nunca repositorios.
 *
 * <p>Los errores se devuelven como {@code application/problem+json} (ProblemDetail).
 *
 * <p>Cada endpoint declara con {@code @PreAuthorize} qué roles pueden llamarlo (O-06). La regla
 * de los comentarios internos sigue en ComentarioService.
 */
@RestController
@RequestMapping("/api/v1/tickets/{ticketId}/comentarios")
@Tag(name = "Comentarios", description = "Comentarios de un ticket (RF-07). Los comentarios "
        + "internos solo los escriben y los ven TECNICO y ADMIN.")
@ApiResponses({
    @ApiResponse(responseCode = "401", description = "Falta el token o ya expiró",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class))),
    @ApiResponse(responseCode = "404",
            description = "El ticket no existe o el usuario no tiene permiso de verlo",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
})
public class ComentarioController {

    private static final String PROBLEMA = "application/problem+json";

    private final ComentarioService comentarioService;
    private final UsuarioActual usuarioActual;

    public ComentarioController(ComentarioService comentarioService, UsuarioActual usuarioActual) {
        this.comentarioService = comentarioService;
        this.usuarioActual = usuarioActual;
    }

    /**
     * Comentar un ticket. Responde 201 con el comentario.
     * Ejemplo: {"texto":"Ya cambié el cable","interno":false}
     */
    @Operation(summary = "Comentar ticket (RF-07)",
            description = "Agrega un comentario al ticket. Con \"interno\": true solo lo ven "
                    + "TECNICO y ADMIN. El primer comentario de un técnico o administrador "
                    + "marca la primera respuesta del SLA.")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Comentario creado"),
        @ApiResponse(responseCode = "400", description = "Texto vacío o demasiado largo",
                content = @Content(mediaType = PROBLEMA,
                        schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(responseCode = "403",
                description = "Un USUARIO intentó escribir un comentario interno",
                content = @Content(mediaType = PROBLEMA,
                        schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(responseCode = "409", description = "El ticket está CERRADO o CANCELADO",
                content = @Content(mediaType = PROBLEMA,
                        schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PostMapping
    @PreAuthorize("hasAnyRole('USUARIO', 'TECNICO', 'ADMIN')")
    public ResponseEntity<ComentarioResponse> comentar(
            @Parameter(description = "Id del ticket") @PathVariable Long ticketId,
            @Valid @RequestBody CrearComentarioRequest datos) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(comentarioService.comentar(ticketId, datos, usuarioActual.id(), usuarioActual.rol()));
    }

    /**
     * Comentarios del ticket del más viejo al más nuevo. Un USUARIO no ve los internos.
     */
    @Operation(summary = "Listar comentarios (RF-07)",
            description = "Comentarios del ticket, del más viejo al más nuevo. "
                    + "Un USUARIO no ve los comentarios internos.")
    @ApiResponse(responseCode = "200", description = "Lista de comentarios")
    @GetMapping
    @PreAuthorize("hasAnyRole('USUARIO', 'TECNICO', 'ADMIN')")
    public List<ComentarioResponse> listar(
            @Parameter(description = "Id del ticket") @PathVariable Long ticketId) {
        return comentarioService.listar(ticketId, usuarioActual.id(), usuarioActual.rol());
    }
}
