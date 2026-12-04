package mx.edu.tidesk.ti_desk.ticket;

import java.net.URI;
import java.util.Set;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import mx.edu.tidesk.ti_desk.comun.ParametroInvalidoException;
import mx.edu.tidesk.ti_desk.ticket.dto.AsignarTicketRequest;
import mx.edu.tidesk.ti_desk.ticket.dto.CambiarEstadoRequest;
import mx.edu.tidesk.ti_desk.ticket.dto.CambiarPrioridadRequest;
import mx.edu.tidesk.ti_desk.ticket.dto.CrearTicketRequest;
import mx.edu.tidesk.ti_desk.ticket.dto.FiltroTickets;
import mx.edu.tidesk.ti_desk.ticket.dto.PaginaResponse;
import mx.edu.tidesk.ti_desk.ticket.dto.TicketDetalleResponse;
import mx.edu.tidesk.ti_desk.ticket.dto.TicketResponse;
import mx.edu.tidesk.ti_desk.usuario.UsuarioActual;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * API REST de tickets. Solo usa servicios, nunca repositorios.
 *
 * <p>Los errores se devuelven como {@code application/problem+json} (ProblemDetail).
 *
 * <p>Cada endpoint declara con {@code @PreAuthorize} qué roles pueden llamarlo (O-06). Las reglas
 * finas (por ejemplo, quién puede hacer cada cambio de estado) siguen en TicketService.
 */
@RestController
@RequestMapping("/api/v1/tickets")
@Tag(name = "Tickets", description = "Alta, consulta, asignación, estados y prioridad de "
        + "tickets (RF-04 a RF-08, RF-10). Cada rol ve solo los tickets que le corresponden: "
        + "USUARIO los que creó, TECNICO los asignados a él y los que no tienen técnico, "
        + "ADMIN todos.")
@ApiResponses({
    @ApiResponse(responseCode = "401", description = "Falta el token o ya expiró",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
})
public class TicketController {

    private static final String PROBLEMA = "application/problem+json";

    static final int TAMANO_MAXIMO = 100;
    private static final Set<String> CAMPOS_ORDENABLES =
            Set.of("creadoEn", "prioridad", "estado", "fechaLimiteSla", "folio");

    private final TicketService ticketService;
    private final UsuarioActual usuarioActual;

    public TicketController(TicketService ticketService, UsuarioActual usuarioActual) {
        this.ticketService = ticketService;
        this.usuarioActual = usuarioActual;
    }

    /**
     * RF-04: crear ticket. Responde 201 con el encabezado Location.
     */
    @Operation(summary = "Crear ticket (RF-04)",
            description = "Cualquier usuario autenticado crea un ticket. Se genera el folio "
                    + "TID-AAAA-NNNNN, el estado inicial es ABIERTO y la fecha límite del SLA "
                    + "se calcula con la prioridad. El activo es opcional y no puede estar "
                    + "dado de baja.")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Ticket creado",
                headers = @Header(name = "Location", description = "URL del ticket creado")),
        @ApiResponse(responseCode = "400", description = "Datos inválidos (detalle por campo)",
                content = @Content(mediaType = PROBLEMA,
                        schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(responseCode = "404", description = "El activo indicado no existe",
                content = @Content(mediaType = PROBLEMA,
                        schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(responseCode = "409", description = "El activo indicado está dado de baja",
                content = @Content(mediaType = PROBLEMA,
                        schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PostMapping
    @PreAuthorize("hasAnyRole('USUARIO', 'TECNICO', 'ADMIN')")
    public ResponseEntity<TicketResponse> crear(@Valid @RequestBody CrearTicketRequest datos) {
        TicketResponse creado = ticketService.crear(datos, usuarioActual.id());
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(creado.id())
                .toUri();
        return ResponseEntity.created(ubicacion).body(creado);
    }

    /**
     * RF-05: listar tickets con filtros opcionales y paginación.
     * Ejemplo: GET /api/v1/tickets?estado=ABIERTO&prioridad=ALTA&page=0&size=20&sort=creadoEn,desc
     */
    @Operation(summary = "Listar tickets (RF-05)",
            description = "Lista paginada con filtros opcionales. El resultado depende del rol: "
                    + "USUARIO ve los que creó, TECNICO los asignados a él y los que no tienen "
                    + "técnico, ADMIN todos.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Página de tickets"),
        @ApiResponse(responseCode = "400", description = "Paginación, orden o filtro inválidos",
                content = @Content(mediaType = PROBLEMA,
                        schema = @Schema(implementation = ProblemDetail.class)))
    })
    @GetMapping
    @PreAuthorize("hasAnyRole('USUARIO', 'TECNICO', 'ADMIN')")
    public PaginaResponse<TicketResponse> listar(
            @Parameter(description = "Filtrar por estado")
            @RequestParam(required = false) EstadoTicket estado,
            @Parameter(description = "Filtrar por prioridad")
            @RequestParam(required = false) Prioridad prioridad,
            @Parameter(description = "Filtrar por id del técnico asignado")
            @RequestParam(required = false) Long tecnicoId,
            @Parameter(description = "true = solo vencidos; false = solo no vencidos")
            @RequestParam(required = false) Boolean vencido,
            @Parameter(description = "Número de página, empieza en 0")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Tamaño de página, máximo " + TAMANO_MAXIMO)
            @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "campo,dirección. Campos: creadoEn, prioridad, estado, "
                    + "fechaLimiteSla, folio. Dirección: asc o desc", example = "creadoEn,desc")
            @RequestParam(defaultValue = "creadoEn,desc") String sort) {

        FiltroTickets filtro = new FiltroTickets(estado, prioridad, tecnicoId, vencido);
        return ticketService.listar(filtro, paginacion(page, size, sort),
                usuarioActual.id(), usuarioActual.rol());
    }

    /**
     * Detalle del ticket con sus comentarios e historial. 404 si no existe o no es visible.
     */
    @Operation(summary = "Detalle del ticket",
            description = "Devuelve el ticket con sus comentarios y su historial de estados. "
                    + "Un USUARIO no ve los comentarios internos.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Detalle del ticket"),
        @ApiResponse(responseCode = "404",
                description = "El ticket no existe o el usuario no tiene permiso de verlo",
                content = @Content(mediaType = PROBLEMA,
                        schema = @Schema(implementation = ProblemDetail.class)))
    })
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('USUARIO', 'TECNICO', 'ADMIN')")
    public TicketDetalleResponse detalle(
            @Parameter(description = "Id del ticket") @PathVariable Long id) {
        return ticketService.detalle(id, usuarioActual.id(), usuarioActual.rol());
    }

    /**
     * RF-08: cambiar el estado del ticket. Responde 200 con el ticket actualizado,
     * 403 si al usuario no le toca ese cambio y 409 si la transición no se permite.
     * Ejemplo: PATCH /api/v1/tickets/15/estado  {"estado":"EN_PROCESO","motivo":"Reviso el switch"}
     */
    @Operation(summary = "Cambiar estado (RF-08)",
            description = "Aplica la máquina de estados: ABIERTO → ASIGNADO o CANCELADO; "
                    + "ASIGNADO → EN_PROCESO o CANCELADO; EN_PROCESO → EN_ESPERA o RESUELTO; "
                    + "EN_ESPERA → EN_PROCESO; RESUELTO → CERRADO o EN_PROCESO. CERRADO y "
                    + "CANCELADO son finales. Cada cambio queda en el historial con su motivo.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Estado actualizado"),
        @ApiResponse(responseCode = "400", description = "Datos inválidos",
                content = @Content(mediaType = PROBLEMA,
                        schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(responseCode = "403", description = "Al usuario no le toca ese cambio",
                content = @Content(mediaType = PROBLEMA,
                        schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(responseCode = "404", description = "El ticket no existe o no es visible",
                content = @Content(mediaType = PROBLEMA,
                        schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(responseCode = "409",
                description = "Transición no permitida o el ticket cambió al mismo tiempo",
                content = @Content(mediaType = PROBLEMA,
                        schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PatchMapping("/{id}/estado")
    @PreAuthorize("hasAnyRole('USUARIO', 'TECNICO', 'ADMIN')")
    public TicketResponse cambiarEstado(
            @Parameter(description = "Id del ticket") @PathVariable Long id,
            @Valid @RequestBody CambiarEstadoRequest datos) {
        return ticketService.cambiarEstado(id, datos, usuarioActual.id(), usuarioActual.rol());
    }

    /**
     * RF-06: asignar el ticket. El ADMIN manda {"tecnicoId": 3}; el TÉCNICO puede
     * mandar el cuerpo vacío para autoasignarse. Responde 200 con el ticket asignado,
     * 403 si el rol no puede asignar y 409 si ya lo tomó otro técnico.
     */
    @Operation(summary = "Asignar ticket (RF-06)",
            description = "El ADMIN asigna mandando {\"tecnicoId\": 3}. El TECNICO se autoasigna "
                    + "con el cuerpo vacío. El bloqueo optimista evita que dos técnicos tomen "
                    + "el mismo ticket.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Ticket asignado"),
        @ApiResponse(responseCode = "400", description = "El técnico indicado no es válido",
                content = @Content(mediaType = PROBLEMA,
                        schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(responseCode = "403", description = "El rol no puede asignar",
                content = @Content(mediaType = PROBLEMA,
                        schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(responseCode = "404", description = "El ticket no existe",
                content = @Content(mediaType = PROBLEMA,
                        schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(responseCode = "409", description = "Otro técnico ya tomó el ticket",
                content = @Content(mediaType = PROBLEMA,
                        schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PatchMapping("/{id}/asignacion")
    @PreAuthorize("hasAnyRole('TECNICO', 'ADMIN')")
    public TicketResponse asignar(
            @Parameter(description = "Id del ticket") @PathVariable Long id,
            @Valid @RequestBody(required = false) AsignarTicketRequest datos) {
        return ticketService.asignar(id, datos, usuarioActual.id(), usuarioActual.rol());
    }

    /**
     * RF-10: cambiar la prioridad del ticket (solo ADMIN). Recalcula la fecha límite del SLA.
     * Ejemplo: PATCH /api/v1/tickets/15/prioridad  {"prioridad":"ALTA"}
     */
    @Operation(summary = "Cambiar prioridad (RF-10)",
            description = "Solo ADMIN. Recalcula la fecha límite del SLA desde la fecha de "
                    + "creación y actualiza las marcas de vencido y en riesgo.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Prioridad actualizada"),
        @ApiResponse(responseCode = "400", description = "Datos inválidos",
                content = @Content(mediaType = PROBLEMA,
                        schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(responseCode = "403", description = "El usuario no es ADMIN",
                content = @Content(mediaType = PROBLEMA,
                        schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(responseCode = "404", description = "El ticket no existe",
                content = @Content(mediaType = PROBLEMA,
                        schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(responseCode = "409", description = "El ticket cambió al mismo tiempo",
                content = @Content(mediaType = PROBLEMA,
                        schema = @Schema(implementation = ProblemDetail.class)))
    })
    @PatchMapping("/{id}/prioridad")
    @PreAuthorize("hasRole('ADMIN')")
    public TicketResponse cambiarPrioridad(
            @Parameter(description = "Id del ticket") @PathVariable Long id,
            @Valid @RequestBody CambiarPrioridadRequest datos) {
        return ticketService.cambiarPrioridad(id, datos, usuarioActual.rol());
    }


    static Pageable paginacion(int page, int size, String sort) {
        if (page < 0) {
            throw new ParametroInvalidoException("'page' no puede ser negativo");
        }
        if (size < 1) {
            throw new ParametroInvalidoException("'size' debe ser al menos 1");
        }
        String[] partes = sort.split(",");
        String campo = partes[0].strip();
        if (!CAMPOS_ORDENABLES.contains(campo)) {
            throw new ParametroInvalidoException(
                    "No se puede ordenar por '" + campo + "'. Campos permitidos: " + CAMPOS_ORDENABLES);
        }
        Sort.Direction direccion = Sort.Direction.DESC;
        if (partes.length > 1) {
            direccion = Sort.Direction.fromOptionalString(partes[1].strip())
                    .orElseThrow(() -> new ParametroInvalidoException(
                            "La dirección de orden debe ser 'asc' o 'desc'"));
        }
        return PageRequest.of(page, Math.min(size, TAMANO_MAXIMO), Sort.by(direccion, campo));
    }
}
