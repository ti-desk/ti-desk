package mx.edu.tidesk.ti_desk.ticket.indicadores;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import jakarta.persistence.EntityManagerFactory;
import mx.edu.tidesk.ti_desk.IntegracionBaseTest;
import mx.edu.tidesk.ti_desk.activo.Activo;
import mx.edu.tidesk.ti_desk.activo.ActivoRepository;
import mx.edu.tidesk.ti_desk.activo.TipoActivo;
import mx.edu.tidesk.ti_desk.ticket.Categoria;
import mx.edu.tidesk.ti_desk.ticket.EstadoTicket;
import mx.edu.tidesk.ti_desk.ticket.Prioridad;
import mx.edu.tidesk.ti_desk.ticket.Ticket;
import mx.edu.tidesk.ti_desk.ticket.TicketRepository;
import mx.edu.tidesk.ti_desk.usuario.Rol;
import mx.edu.tidesk.ti_desk.usuario.Usuario;
import mx.edu.tidesk.ti_desk.usuario.UsuarioRepository;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Indicadores del dashboard (RF-15) con PostgreSQL real.
 *
 * <p>La base se comparte con otras pruebas, así que cada prueba crea sus tickets en un mes
 * propio del año 2031 (nadie más crea tickets en esas fechas) y consulta solo ese mes.
 */
class IndicadoresTicketIntegracionTest extends IntegracionBaseTest {

    @Autowired
    IndicadoresTicketService servicio;

    @Autowired
    TicketRepository tickets;

    @Autowired
    UsuarioRepository usuarios;

    @Autowired
    ActivoRepository activos;

    @Autowired
    EntityManagerFactory emf;

    private Usuario solicitante;

    @BeforeEach
    void preparar() {
        solicitante = usuario();
    }

    @Test
    void elResumenCuentaAbiertosVencidosResueltosYPromedioSoloDelRango() {
        Instant mes = Instant.parse("2031-01-01T00:00:00Z");
        Instant hasta = Instant.parse("2031-02-01T00:00:00Z");
        ticket(mes.plus(horas(1)), EstadoTicket.ABIERTO, Prioridad.MEDIA, false, null, null);
        ticket(mes.plus(horas(2)), EstadoTicket.EN_PROCESO, Prioridad.ALTA, true, null, null);
        ticket(mes.plus(horas(3)), EstadoTicket.EN_ESPERA, Prioridad.BAJA, true, null, null);
        // Resueltos en 2 h y en 6 h: promedio 4 h. El vencido de un resuelto no cuenta como vencido.
        ticket(mes.plus(horas(4)), EstadoTicket.RESUELTO, Prioridad.ALTA, true, horas(2), null);
        ticket(mes.plus(horas(5)), EstadoTicket.CERRADO, Prioridad.ALTA, false, horas(6), null);
        ticket(mes.plus(horas(6)), EstadoTicket.CANCELADO, Prioridad.BAJA, false, null, null);
        // Fuera del rango: justo en 'hasta' y un día antes de 'desde'.
        ticket(hasta, EstadoTicket.ABIERTO, Prioridad.MEDIA, true, null, null);
        ticket(mes.minus(horas(24)), EstadoTicket.RESUELTO, Prioridad.MEDIA, false, horas(50), null);

        ResumenTickets resumen = unaConsulta(() -> servicio.resumen(mes, hasta));

        assertThat(resumen).isEqualTo(new ResumenTickets(6, 3, 2, 2, 4.0));
    }

    @Test
    void elCumplimientoSeparaPorPrioridadLosResueltosATiempo() {
        Instant mes = Instant.parse("2031-03-01T00:00:00Z");
        Instant hasta = Instant.parse("2031-04-01T00:00:00Z");
        // ALTA (límite 24 h): dos a tiempo (uno justo en el límite) y uno tarde.
        ticket(mes.plus(horas(1)), EstadoTicket.RESUELTO, Prioridad.ALTA, false, horas(10), horas(24));
        ticket(mes.plus(horas(2)), EstadoTicket.CERRADO, Prioridad.ALTA, false, horas(24), horas(24));
        ticket(mes.plus(horas(3)), EstadoTicket.RESUELTO, Prioridad.ALTA, true, horas(30), horas(24));
        // CRITICA (límite 4 h): uno tarde. Uno abierto que no cuenta.
        ticket(mes.plus(horas(4)), EstadoTicket.CERRADO, Prioridad.CRITICA, true, horas(5), horas(4));
        ticket(mes.plus(horas(5)), EstadoTicket.EN_PROCESO, Prioridad.CRITICA, false, null, horas(4));

        List<CumplimientoSla> resultado = unaConsulta(
                () -> servicio.cumplimientoSlaPorPrioridad(mes, hasta));

        assertThat(resultado).containsExactly(
                new CumplimientoSla(Prioridad.CRITICA, 1, 0, 0.0),
                new CumplimientoSla(Prioridad.ALTA, 3, 2, 66.7),
                new CumplimientoSla(Prioridad.MEDIA, 0, 0, null),
                new CumplimientoSla(Prioridad.BAJA, 0, 0, null));
    }

    @Test
    void elTopTraeLosCincoActivosConMasTicketsSinCanceladosEnUnaSolaConsulta() {
        Instant mes = Instant.parse("2031-05-01T00:00:00Z");
        Instant hasta = Instant.parse("2031-06-01T00:00:00Z");
        String prefijo = "IND-" + UUID.randomUUID().toString().substring(0, 6) + "-";
        Activo a = activo(prefijo + "A", TipoActivo.LAPTOP);
        Activo b = activo(prefijo + "B", TipoActivo.IMPRESORA);
        Activo c = activo(prefijo + "C", TipoActivo.SWITCH);
        Activo d = activo(prefijo + "D", TipoActivo.PROYECTOR);
        Activo e = activo(prefijo + "E", TipoActivo.ESCRITORIO);
        Activo f = activo(prefijo + "F", TipoActivo.ACCESS_POINT);
        fallas(b, mes, 5);
        fallas(a, mes, 4);
        fallas(c, mes, 3);
        fallas(d, mes, 3);
        fallas(e, mes, 2);
        fallas(f, mes, 1);
        // Los cancelados y los de otro mes no cuentan: F no debe subir al top.
        for (int i = 0; i < 6; i++) {
            ticketConActivo(f, mes.plus(horas(100 + i)), EstadoTicket.CANCELADO);
            ticketConActivo(f, hasta.plus(horas(i)), EstadoTicket.ABIERTO);
        }

        List<ActivoConFallas> top = unaConsulta(() -> servicio.topActivosConFallas(mes, hasta));

        assertThat(top).extracting(ActivoConFallas::etiquetaInventario, ActivoConFallas::tickets)
                .containsExactly(
                        tuple(b.getEtiquetaInventario(), 5L),
                        tuple(a.getEtiquetaInventario(), 4L),
                        tuple(c.getEtiquetaInventario(), 3L),
                        tuple(d.getEtiquetaInventario(), 3L),
                        tuple(e.getEtiquetaInventario(), 2L));
        assertThat(top.get(0).tipo()).isEqualTo(TipoActivo.IMPRESORA);
        assertThat(top.get(0).activoId()).isEqualTo(b.getId());
    }

    @Test
    void unRangoSinTicketsDevuelveCeros() {
        Instant desde = Instant.parse("2031-07-01T00:00:00Z");
        Instant hasta = Instant.parse("2031-08-01T00:00:00Z");

        assertThat(servicio.resumen(desde, hasta)).isEqualTo(new ResumenTickets(0, 0, 0, 0, null));
        assertThat(servicio.cumplimientoSlaPorPrioridad(desde, hasta))
                .allSatisfy(c -> assertThat(c.resueltos()).isZero());
        assertThat(servicio.topActivosConFallas(desde, hasta)).isEmpty();
    }

    /** Ejecuta la consulta y verifica que se resolvió con una sola sentencia SQL (sin N+1). */
    private <T> T unaConsulta(Supplier<T> consulta) {
        Statistics estadisticas = emf.unwrap(SessionFactory.class).getStatistics();
        estadisticas.setStatisticsEnabled(true);
        estadisticas.clear();
        try {
            T resultado = consulta.get();
            assertThat(estadisticas.getPrepareStatementCount()).isEqualTo(1);
            return resultado;
        } finally {
            estadisticas.setStatisticsEnabled(false);
        }
    }

    private static Duration horas(long horas) {
        return Duration.ofHours(horas);
    }

    private void fallas(Activo activo, Instant mes, int cuantas) {
        for (int i = 0; i < cuantas; i++) {
            ticketConActivo(activo, mes.plus(horas(i + 1)), EstadoTicket.ABIERTO);
        }
    }

    private void ticketConActivo(Activo activo, Instant creadoEn, EstadoTicket estado) {
        Ticket t = nuevoTicket(creadoEn, estado, Prioridad.MEDIA);
        t.setActivo(activo);
        tickets.save(t);
    }

    /**
     * @param resueltoDespues tiempo entre la creación y la resolución; null si no está resuelto
     * @param plazo           horas del SLA para la fecha límite; null usa 48 h
     */
    private void ticket(Instant creadoEn, EstadoTicket estado, Prioridad prioridad, boolean vencido,
                        Duration resueltoDespues, Duration plazo) {
        Ticket t = nuevoTicket(creadoEn, estado, prioridad);
        t.setFechaLimiteSla(creadoEn.plus(plazo != null ? plazo : horas(48)));
        t.setSlaVencido(vencido);
        if (resueltoDespues != null) {
            t.setResueltoEn(creadoEn.plus(resueltoDespues));
        }
        tickets.save(t);
    }

    private Ticket nuevoTicket(Instant creadoEn, EstadoTicket estado, Prioridad prioridad) {
        Ticket t = new Ticket();
        t.setFolio("IND-" + UUID.randomUUID().toString().substring(0, 12));
        t.setTitulo("Ticket de prueba de indicadores");
        t.setDescripcion("Creado por IndicadoresTicketIntegracionTest");
        t.setCategoria(Categoria.EQUIPO);
        t.setPrioridad(prioridad);
        t.setEstado(estado);
        t.setSolicitante(solicitante);
        t.setCreadoEn(creadoEn);
        t.setFechaLimiteSla(creadoEn.plus(horas(48)));
        return t;
    }

    private Activo activo(String etiqueta, TipoActivo tipo) {
        Activo a = new Activo();
        a.setEtiquetaInventario(etiqueta);
        a.setTipo(tipo);
        a.setMarca("Marca de prueba");
        return activos.save(a);
    }

    private Usuario usuario() {
        String id = UUID.randomUUID().toString().substring(0, 8);
        Usuario u = new Usuario();
        u.setNombre("Prueba " + id);
        u.setEmail("prueba." + id + "@unistmo.edu.mx");
        u.setPasswordHash("$2a$10$hashDePruebaNoSeUsaParaLogin..........................");
        u.setRol(Rol.USUARIO);
        return usuarios.save(u);
    }
}
