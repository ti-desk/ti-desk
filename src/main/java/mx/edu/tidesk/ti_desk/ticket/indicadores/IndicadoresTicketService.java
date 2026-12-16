package mx.edu.tidesk.ti_desk.ticket.indicadores;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import mx.edu.tidesk.ti_desk.activo.TipoActivo;
import mx.edu.tidesk.ti_desk.comun.ParametroInvalidoException;
import mx.edu.tidesk.ti_desk.ticket.Prioridad;
import mx.edu.tidesk.ti_desk.ticket.indicadores.IndicadoresTicketRepository.FilaCumplimiento;
import mx.edu.tidesk.ti_desk.ticket.indicadores.IndicadoresTicketRepository.FilaResumen;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Indicadores de tickets para el dashboard (RF-15). Los usa el DashboardService.
 *
 * <p>Todos los métodos reciben un rango [desde, hasta) sobre la fecha de creación del ticket
 * y responden 400 si falta alguna fecha o si desde no es anterior a hasta.
 */
@Service
@Transactional(readOnly = true)
public class IndicadoresTicketService {

    /** Cuántos activos trae el top por defecto (RF-15). */
    public static final int TOP_ACTIVOS = 5;

    /** Máximo de activos que se pueden pedir en el top. */
    public static final int TOP_MAXIMO = 50;

    private final IndicadoresTicketRepository repositorio;

    public IndicadoresTicketService(IndicadoresTicketRepository repositorio) {
        this.repositorio = repositorio;
    }

    /** Total, abiertos, vencidos, resueltos y tiempo promedio de resolución. */
    public ResumenTickets resumen(Instant desde, Instant hasta) {
        validarRango(desde, hasta);
        FilaResumen fila = repositorio.resumen(desde, hasta);
        return new ResumenTickets(
                valor(fila.getTotal()),
                valor(fila.getAbiertos()),
                valor(fila.getVencidos()),
                valor(fila.getResueltos()),
                redondear(fila.getPromedioHoras(), 2));
    }

    /**
     * Cumplimiento de SLA de cada prioridad, siempre en el orden CRITICA, ALTA, MEDIA, BAJA.
     * Una prioridad sin tickets resueltos aparece con 0 y porcentaje null.
     */
    public List<CumplimientoSla> cumplimientoSlaPorPrioridad(Instant desde, Instant hasta) {
        validarRango(desde, hasta);
        Map<String, FilaCumplimiento> porPrioridad = repositorio
                .cumplimientoPorPrioridad(desde, hasta).stream()
                .collect(Collectors.toMap(FilaCumplimiento::getPrioridad, Function.identity()));
        return Arrays.stream(Prioridad.values())
                .map(p -> cumplimiento(p, porPrioridad.get(p.name())))
                .toList();
    }

    /** Top 5 de activos con más tickets en el rango. */
    public List<ActivoConFallas> topActivosConFallas(Instant desde, Instant hasta) {
        return topActivosConFallas(desde, hasta, TOP_ACTIVOS);
    }

    /** Top de activos con más tickets en el rango, con el límite indicado (1 a 50). */
    public List<ActivoConFallas> topActivosConFallas(Instant desde, Instant hasta, int limite) {
        validarRango(desde, hasta);
        if (limite < 1 || limite > TOP_MAXIMO) {
            throw new ParametroInvalidoException(
                    "El límite del top debe estar entre 1 y " + TOP_MAXIMO + ".");
        }
        return repositorio.activosConMasFallas(desde, hasta, limite).stream()
                .map(f -> new ActivoConFallas(f.getActivoId(), f.getEtiquetaInventario(),
                        TipoActivo.valueOf(f.getTipo()), f.getMarca(), f.getModelo(),
                        f.getUbicacion(), valor(f.getTickets())))
                .toList();
    }

    static void validarRango(Instant desde, Instant hasta) {
        if (desde == null || hasta == null) {
            throw new ParametroInvalidoException("Indica las fechas 'desde' y 'hasta'.");
        }
        if (!desde.isBefore(hasta)) {
            throw new ParametroInvalidoException("La fecha 'desde' debe ser anterior a 'hasta'.");
        }
    }

    private static CumplimientoSla cumplimiento(Prioridad prioridad, FilaCumplimiento fila) {
        if (fila == null || valor(fila.getResueltos()) == 0) {
            return new CumplimientoSla(prioridad, 0, 0, null);
        }
        long resueltos = valor(fila.getResueltos());
        long dentro = valor(fila.getDentroDeSla());
        return new CumplimientoSla(prioridad, resueltos, dentro,
                redondear(dentro * 100.0 / resueltos, 1));
    }

    private static long valor(Long numero) {
        return numero != null ? numero : 0L;
    }

    private static Double redondear(Double numero, int decimales) {
        if (numero == null) {
            return null;
        }
        return BigDecimal.valueOf(numero).setScale(decimales, RoundingMode.HALF_UP).doubleValue();
    }
}
