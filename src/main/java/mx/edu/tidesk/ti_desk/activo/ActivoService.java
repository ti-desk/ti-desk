package mx.edu.tidesk.ti_desk.activo;

import java.util.List;

import mx.edu.tidesk.ti_desk.activo.dto.ActivoRequest;
import mx.edu.tidesk.ti_desk.activo.dto.ActivoResponse;
import mx.edu.tidesk.ti_desk.comun.RecursoDuplicadoException;
import mx.edu.tidesk.ti_desk.comun.RecursoNoEncontradoException;
import mx.edu.tidesk.ti_desk.ticket.Ticket;
import mx.edu.tidesk.ti_desk.ticket.TicketRepository;
import mx.edu.tidesk.ti_desk.usuario.Usuario;
import mx.edu.tidesk.ti_desk.usuario.UsuarioRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Inventario de activos (RF-13). Recibe y devuelve DTO; la entidad no sale de aquí (ADR-002).
 */
@Service
public class ActivoService {

    private final ActivoRepository activos;
    private final UsuarioRepository usuarios;
    private final TicketRepository tickets; // <-- Nueva dependencia

    // Constructor ÚNICO con las 3 dependencias
    public ActivoService(ActivoRepository activos, UsuarioRepository usuarios, TicketRepository tickets) {
        this.activos = activos;
        this.usuarios = usuarios;
        this.tickets = tickets;
    }

    /**
     * Busca activos por etiqueta o número de serie (ambos opcionales).
     * Si no se envían parámetros, devuelve todos los activos.
     */
    @Transactional(readOnly = true)
    public List<ActivoResponse> buscar(String etiqueta, String serie) {
        return activos.buscarPorFiltros(
                etiqueta != null ? etiqueta.trim() : null,
                serie != null ? serie.trim() : null
        ).stream()
                .map(ActivoResponse::de)
                .toList();
    }

    /**
     * Detalle de un activo.
     * @throws RecursoNoEncontradoException si no existe (404)
     */
    @Transactional(readOnly = true)
    public ActivoResponse obtener(Long id) {
        return ActivoResponse.de(buscar(id));
    }

    /**
     * Actualiza un activo existente.
     * @throws RecursoNoEncontradoException si el activo no existe (404)
     * @throws RecursoDuplicadoException si la nueva etiqueta ya está en uso por otro activo (409)
     */
    @Transactional
    public ActivoResponse actualizar(Long id, ActivoRequest datos) {
        Activo activo = buscar(id);

        // Validar que la nueva etiqueta no choque con la de OTRO activo
        if (!activo.getEtiquetaInventario().equalsIgnoreCase(datos.etiquetaInventario().trim()) 
            && activos.existsByEtiquetaInventarioIgnoreCase(datos.etiquetaInventario().trim())) {
            throw new RecursoDuplicadoException("La etiqueta de inventario ya está registrada por otro activo.");
        }

        activo.setEtiquetaInventario(datos.etiquetaInventario().trim());
        activo.setTipo(datos.tipo());
        activo.setMarca(datos.marca());
        activo.setModelo(datos.modelo());
        activo.setNumeroSerie(datos.numeroSerie());
        activo.setUbicacion(datos.ubicacion());
        activo.setFechaAdquisicion(datos.fechaAdquisicion());
        // No se toca el estado: la edición no permite cambiar a BAJA

        if (datos.responsableId() != null) {
            Usuario responsable = usuarios.findById(datos.responsableId())
                    .orElseThrow(() -> new RecursoNoEncontradoException(
                            "No existe el usuario con id " + datos.responsableId()));
            activo.setResponsable(responsable);
        } else {
            activo.setResponsable(null); // Si no se manda responsable, se quita
        }

        return ActivoResponse.de(activos.save(activo));
    }

    /**
     * Da de alta un activo. Siempre empieza en estado ACTIVO.
     * @throws RecursoNoEncontradoException si el responsable indicado no existe (404)
     * @throws RecursoDuplicadoException si la etiqueta ya existe (409)
     */
    @Transactional
    public ActivoResponse crear(ActivoRequest datos) {
        
        // Verificamos si la etiqueta ya existe (ignorando mayúsculas/minúsculas)
        if (activos.existsByEtiquetaInventarioIgnoreCase(datos.etiquetaInventario().trim())) {
            throw new RecursoDuplicadoException("La etiqueta de inventario ya está registrada.");
        }

        Activo activo = new Activo();
        activo.setEtiquetaInventario(datos.etiquetaInventario().trim());
        activo.setTipo(datos.tipo());
        activo.setMarca(datos.marca());
        activo.setModelo(datos.modelo());
        activo.setNumeroSerie(datos.numeroSerie());
        activo.setUbicacion(datos.ubicacion());
        activo.setFechaAdquisicion(datos.fechaAdquisicion());
        // El estado no se recibe: la entidad ya inicia en ACTIVO.

        if (datos.responsableId() != null) {
            Usuario responsable = usuarios.findById(datos.responsableId())
                    .orElseThrow(() -> new RecursoNoEncontradoException(
                            "No existe el usuario con id " + datos.responsableId()));
            activo.setResponsable(responsable);
        }
        return ActivoResponse.de(activos.save(activo));
    }

    /**
     * Da de baja lógica a un activo (lo marca como BAJA).
     * @throws RecursoNoEncontradoException si el activo no existe (404)
     */
    @Transactional
    public void darDeBaja(Long id) {
        Activo activo = buscar(id);
        activo.setEstado(EstadoActivo.BAJA);
        activos.save(activo);
    }
    /**
     * Consulta los tickets asociados a un activo.
     * @throws RecursoNoEncontradoException si el activo no existe (404)
     */
    @Transactional(readOnly = true)
    public Page<Ticket> obtenerHistorialTickets(Long activoId, Pageable pageable) {
        // Validar que el activo exista
        buscar(activoId);

        // Buscar los tickets
        return tickets.findByActivoId(activoId, pageable);
    }

    private Activo buscar(Long id) {
        return activos.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No existe el activo con id " + id));
    }
}