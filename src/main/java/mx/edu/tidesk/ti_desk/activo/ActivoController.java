package mx.edu.tidesk.ti_desk.activo;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import mx.edu.tidesk.ti_desk.activo.dto.ActivoRequest;
import mx.edu.tidesk.ti_desk.activo.dto.ActivoResponse;
import mx.edu.tidesk.ti_desk.ticket.Ticket;


import mx.edu.tidesk.ti_desk.ticket.Ticket;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * API del inventario de activos (RF-13).
 * ADMIN da de alta; ADMIN y TECNICO consultan; USUARIO no tiene acceso.
 * Solo recibe y responde; las reglas viven en ActivoService (ADR-002).
 */
@RestController
@RequestMapping("/api/v1/activos")
public class ActivoController {

    private final ActivoService activoService;

    public ActivoController(ActivoService activoService) {
        this.activoService = activoService;
    }

    /** Lista de activos. Solo ADMIN y TECNICO. */
        /** Lista de activos con filtros opcionales por etiqueta o número de serie. Solo ADMIN y TECNICO. */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'TECNICO')")
    public List<ActivoResponse> listar(
            @RequestParam(required = false) String etiqueta,
            @RequestParam(required = false) String serie) {
        return activoService.buscar(etiqueta, serie);
    }

    /** Detalle de un activo. 404 si no existe. Solo ADMIN y TECNICO. */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'TECNICO')")
    public ActivoResponse detalle(@PathVariable Long id) {
        return activoService.obtener(id);
    }

    /** Alta de un activo. Responde 201 con el encabezado Location. Solo ADMIN. */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ActivoResponse> crear(@Valid @RequestBody ActivoRequest datos) {
        ActivoResponse creado = activoService.crear(datos);
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(creado.id())
                .toUri();
        return ResponseEntity.created(ubicacion).body(creado);
    }

        /** Baja lógica de un activo (cambia estado a INACTIVO). 404 si no existe. Solo ADMIN. */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> darDeBaja(@PathVariable Long id) {
        activoService.darDeBaja(id);
        return ResponseEntity.noContent().build(); // Devuelve 204 No Content
    }

        /** Actualiza un activo existente. 404 si no existe. Solo ADMIN. */
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ActivoResponse> actualizar(@PathVariable Long id, @Valid @RequestBody ActivoRequest datos) {
        return ResponseEntity.ok(activoService.actualizar(id, datos));
    }

        /** Consulta el historial de tickets asociados a un activo. Solo ADMIN y TECNICO. */
    @GetMapping("/{id}/tickets")
    @PreAuthorize("hasAnyRole('ADMIN', 'TECNICO')")
    public ResponseEntity<Page<Ticket>> verHistorial(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(activoService.obtenerHistorialTickets(id, pageable));
    }

}