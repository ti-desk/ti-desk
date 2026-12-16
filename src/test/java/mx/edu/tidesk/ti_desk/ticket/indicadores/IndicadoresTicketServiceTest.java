package mx.edu.tidesk.ti_desk.ticket.indicadores;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import mx.edu.tidesk.ti_desk.activo.TipoActivo;
import mx.edu.tidesk.ti_desk.comun.ParametroInvalidoException;
import mx.edu.tidesk.ti_desk.ticket.Prioridad;
import mx.edu.tidesk.ti_desk.ticket.indicadores.IndicadoresTicketRepository.FilaActivo;
import mx.edu.tidesk.ti_desk.ticket.indicadores.IndicadoresTicketRepository.FilaCumplimiento;
import mx.edu.tidesk.ti_desk.ticket.indicadores.IndicadoresTicketRepository.FilaResumen;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Reglas del servicio de indicadores (RF-15) sin base de datos: validación del rango,
 * redondeo, prioridades sin datos y conversión de los renglones.
 */
class IndicadoresTicketServiceTest {

    private static final Instant DESDE = Instant.parse("2026-11-01T00:00:00Z");
    private static final Instant HASTA = Instant.parse("2026-12-01T00:00:00Z");

    private IndicadoresTicketRepository repositorio;
    private IndicadoresTicketService servicio;

    @BeforeEach
    void preparar() {
        repositorio = mock(IndicadoresTicketRepository.class);
        servicio = new IndicadoresTicketService(repositorio);
    }

    @Test
    void elResumenRedondeaElPromedioADosDecimales() {
        FilaResumen fila = mock(FilaResumen.class);
        when(fila.getTotal()).thenReturn(10L);
        when(fila.getAbiertos()).thenReturn(4L);
        when(fila.getVencidos()).thenReturn(1L);
        when(fila.getResueltos()).thenReturn(5L);
        when(fila.getPromedioHoras()).thenReturn(7.123456);
        when(repositorio.resumen(DESDE, HASTA)).thenReturn(fila);

        ResumenTickets resumen = servicio.resumen(DESDE, HASTA);

        assertThat(resumen).isEqualTo(new ResumenTickets(10, 4, 1, 5, 7.12));
    }

    @Test
    void sinTicketsResueltosElPromedioEsNull() {
        FilaResumen fila = mock(FilaResumen.class);
        when(fila.getTotal()).thenReturn(0L);
        when(fila.getAbiertos()).thenReturn(0L);
        when(fila.getVencidos()).thenReturn(0L);
        when(fila.getResueltos()).thenReturn(0L);
        // PostgreSQL devuelve NULL en avg() cuando no hay renglones que promediar.
        when(fila.getPromedioHoras()).thenReturn(null);
        when(repositorio.resumen(DESDE, HASTA)).thenReturn(fila);

        assertThat(servicio.resumen(DESDE, HASTA).tiempoPromedioResolucionHoras()).isNull();
    }

    @Test
    void elCumplimientoTraeLasCuatroPrioridadesEnOrdenAunqueNoTenganDatos() {
        FilaCumplimiento alta = cumplimiento("ALTA", 3L, 2L);
        when(repositorio.cumplimientoPorPrioridad(DESDE, HASTA)).thenReturn(List.of(alta));

        List<CumplimientoSla> resultado = servicio.cumplimientoSlaPorPrioridad(DESDE, HASTA);

        assertThat(resultado).containsExactly(
                new CumplimientoSla(Prioridad.CRITICA, 0, 0, null),
                new CumplimientoSla(Prioridad.ALTA, 3, 2, 66.7),
                new CumplimientoSla(Prioridad.MEDIA, 0, 0, null),
                new CumplimientoSla(Prioridad.BAJA, 0, 0, null));
    }

    @Test
    void elTopConvierteElTipoYUsaCincoPorDefecto() {
        FilaActivo fila = mock(FilaActivo.class);
        when(fila.getActivoId()).thenReturn(9L);
        when(fila.getEtiquetaInventario()).thenReturn("UTM-LAP-009");
        when(fila.getTipo()).thenReturn("LAPTOP");
        when(fila.getMarca()).thenReturn("Dell");
        when(fila.getTickets()).thenReturn(4L);
        when(repositorio.activosConMasFallas(any(), any(), anyInt())).thenReturn(List.of(fila));

        List<ActivoConFallas> top = servicio.topActivosConFallas(DESDE, HASTA);

        verify(repositorio).activosConMasFallas(DESDE, HASTA, 5);
        assertThat(top).containsExactly(new ActivoConFallas(
                9L, "UTM-LAP-009", TipoActivo.LAPTOP, "Dell", null, null, 4));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, 51})
    void unLimiteFueraDeRangoResponde400(int limite) {
        assertThatThrownBy(() -> servicio.topActivosConFallas(DESDE, HASTA, limite))
                .isInstanceOf(ParametroInvalidoException.class)
                .hasMessageContaining("entre 1 y 50");
        verifyNoInteractions(repositorio);
    }

    @Test
    void desdeIgualOPosteriorAHastaResponde400() {
        assertThatThrownBy(() -> servicio.resumen(HASTA, DESDE))
                .isInstanceOf(ParametroInvalidoException.class)
                .hasMessageContaining("anterior");
        assertThatThrownBy(() -> servicio.cumplimientoSlaPorPrioridad(DESDE, DESDE))
                .isInstanceOf(ParametroInvalidoException.class);
        verifyNoInteractions(repositorio);
    }

    @Test
    void sinFechasResponde400() {
        assertThatThrownBy(() -> servicio.resumen(null, HASTA))
                .isInstanceOf(ParametroInvalidoException.class)
                .hasMessageContaining("'desde' y 'hasta'");
        assertThatThrownBy(() -> servicio.topActivosConFallas(DESDE, null))
                .isInstanceOf(ParametroInvalidoException.class);
        verifyNoInteractions(repositorio);
    }

    private static FilaCumplimiento cumplimiento(String prioridad, Long resueltos, Long dentro) {
        FilaCumplimiento fila = mock(FilaCumplimiento.class);
        when(fila.getPrioridad()).thenReturn(prioridad);
        when(fila.getResueltos()).thenReturn(resueltos);
        when(fila.getDentroDeSla()).thenReturn(dentro);
        return fila;
    }
}
