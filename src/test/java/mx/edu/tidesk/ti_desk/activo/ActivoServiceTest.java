package mx.edu.tidesk.ti_desk.activo;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import mx.edu.tidesk.ti_desk.activo.dto.ActivoRequest;
import mx.edu.tidesk.ti_desk.activo.dto.ActivoResponse;
import mx.edu.tidesk.ti_desk.comun.RecursoNoEncontradoException;
import mx.edu.tidesk.ti_desk.ticket.TicketRepository;
import mx.edu.tidesk.ti_desk.usuario.Usuario;
import mx.edu.tidesk.ti_desk.usuario.UsuarioRepository;
import org.junit.jupiter.api.Test;
//import org.springframework.data.domain.Sort;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias del inventario de activos (RF-13).
 */
class ActivoServiceTest {

    private final TicketRepository tickets = mock(TicketRepository.class);
    private final ActivoRepository activos = mock(ActivoRepository.class);
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final ActivoService servicio = new ActivoService(activos, usuarios,tickets);

    private static ActivoRequest solicitud(Long responsableId) {
        return new ActivoRequest("  TID-LAP-001 ", TipoActivo.LAPTOP, "Dell", "Latitude 5420",
                "SN-123", "Edificio A, aula 101", LocalDate.of(2025, 1, 10), responsableId);
    }

    @Test
    void crearGuardaElActivoEnEstadoActivoYDevuelveElDto() {
        when(activos.save(any(Activo.class))).thenAnswer(i -> {
            Activo a = i.getArgument(0);
            a.setId(7L);
            return a;
        });

        ActivoResponse respuesta = servicio.crear(solicitud(null));

        assertThat(respuesta.id()).isEqualTo(7L);
        assertThat(respuesta.etiquetaInventario()).isEqualTo("TID-LAP-001");
        assertThat(respuesta.tipo()).isEqualTo(TipoActivo.LAPTOP);
        assertThat(respuesta.estado()).isEqualTo(EstadoActivo.ACTIVO);
        assertThat(respuesta.responsableId()).isNull();
    }

    @Test
    void crearConResponsableLoAsigna() {
        Usuario responsable = new Usuario();
        responsable.setId(3L);
        when(usuarios.findById(3L)).thenReturn(Optional.of(responsable));
        when(activos.save(any(Activo.class))).thenAnswer(i -> i.getArgument(0));

        assertThat(servicio.crear(solicitud(3L)).responsableId()).isEqualTo(3L);
    }

    @Test
    void crearConResponsableInexistenteLanza404YNoGuarda() {
        when(usuarios.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.crear(solicitud(99L)))
                .isInstanceOf(RecursoNoEncontradoException.class);
        verify(activos, never()).save(any());
    }

    @Test
    void obtenerActivoInexistenteLanza404() {
        when(activos.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.obtener(99L))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

        @Test
    void listarDevuelveDtos() {
        // Preparar el activo falso
        Activo activo = new Activo();
        activo.setId(1L);
        activo.setEtiquetaInventario("TID-SRV-001");
        activo.setTipo(TipoActivo.SERVIDOR);

        // Simular el nuevo método buscarPorFiltros con parámetros nulos
        when(activos.buscarPorFiltros(null, null)).thenReturn(List.of(activo));

        // Ejecutar
        List<ActivoResponse> lista = servicio.buscar(null, null);

        // Verificar
        assertThat(lista).hasSize(1);
        assertThat(lista.get(0).tipo()).isEqualTo(TipoActivo.SERVIDOR);
    }
        @Test
    void historialDeTicketsDeUnActivoInexistenteLanza404() {
        when(activos.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.obtenerTicketsPorActivo(99L))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void historialDeTicketsDevuelveListaOrdenada() {
        Activo activo = new Activo();
        activo.setId(1L);
        when(activos.findById(1L)).thenReturn(Optional.of(activo));
        when(tickets.findByActivo_IdOrderByCreadoEnDesc(1L)).thenReturn(List.of());

        assertThat(servicio.obtenerTicketsPorActivo(1L)).isEmpty();
    }
} 