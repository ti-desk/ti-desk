package mx.edu.tidesk.ti_desk.sla;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;

import com.jayway.jsonpath.JsonPath;

import mx.edu.tidesk.ti_desk.ApiIntegracionTest;
import mx.edu.tidesk.ti_desk.ticket.TicketRepository;

/**
 * Pruebas de integración de RF-10 (fecha límite del SLA) y RF-11 (revisión de vencidos),
 * con PostgreSQL real, la tabla politica_sla de la migración V3 y tokens reales del login.
 *
 * <p>Las pruebas unitarias de CalculadoraSla, RevisorSlaJob y TicketServicePrioridad ya
 * cubren las reglas con repositorios simulados. Aquí se comprueba lo que solo se ve con la
 * base real: que el cálculo lee la tabla, que la fecha se guarda en UTC sin desfase y que
 * el revisor actualiza las marcas en la base y es idempotente.
 *
 * <p>El revisor programado está apagado en las pruebas (tidesk.sla.revisor.activo=false),
 * así que se arma uno con los beans reales y un {@link Clock} fijo: no se espera a que
 * pasen 5 minutos ni a que venza un plazo real.
 */
class SlaIntegracionTest extends ApiIntegracionTest {

    /**
     * PostgreSQL guarda timestamptz con microsegundos y redondea, mientras que la respuesta
     * del POST trae los nanosegundos de Instant.now(). Por eso lo guardado puede diferir en
     * menos de 1 µs de lo que devolvió la creación (observación O-05).
     */
    private static final org.assertj.core.data.TemporalUnitOffset UN_MICROSEGUNDO =
            within(1, ChronoUnit.MICROS);

    @Autowired
    private TicketRepository tickets;

    @Autowired
    private PoliticaSlaRepository politicas;

    @Autowired
    private ApplicationEventPublisher eventos;

    /** Valores de la migración V3, para restaurar la tabla si una prueba la cambia. */
    @AfterEach
    void restaurarPoliticas() {
        jdbc.update("UPDATE politica_sla SET horas_resolucion = 4 WHERE prioridad = 'CRITICA'");
        jdbc.update("UPDATE politica_sla SET horas_resolucion = 24 WHERE prioridad = 'ALTA'");
        jdbc.update("UPDATE politica_sla SET horas_resolucion = 48 WHERE prioridad = 'MEDIA'");
        jdbc.update("UPDATE politica_sla SET horas_resolucion = 72 WHERE prioridad = 'BAJA'");
    }

    // ------------------------------------------------- RF-10 Fecha límite

    @ParameterizedTest
    @CsvSource({"CRITICA, 4", "ALTA, 24", "MEDIA, 48", "BAJA, 72"})
    void cp026AlCrearElTicketLaFechaLimiteEsCreadoEnMasLasHorasDeSuPrioridad(String prioridad, long horas)
            throws Exception {
        Sesion ana = nuevaSesion("USUARIO");

        HttpResponse<String> respuesta = crearTicket(ana, prioridad);

        assertThat(respuesta.statusCode()).isEqualTo(201);
        Instant creadoEn = instante(respuesta, "$.creadoEn");
        Instant limite = instante(respuesta, "$.fechaLimiteSla");
        assertThat(Duration.between(creadoEn, limite)).isEqualTo(Duration.ofHours(horas));
        assertThat(JsonPath.<Boolean>read(respuesta.body(), "$.slaVencido")).isFalse();

        long id = numero(respuesta, "$.id");
        assertThat(limiteEnBase(id)).as("lo guardado coincide con la respuesta").isCloseTo(limite, UN_MICROSEGUNDO);
    }

    @Test
    void cp027AlCambiarLaPrioridadSeRecalculaDesdeLaCreacionYQuedaEnLaBase() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        Sesion ana = nuevaSesion("USUARIO");
        HttpResponse<String> creado = crearTicket(ana, "BAJA");
        long id = numero(creado, "$.id");
        Instant creadoEn = instante(creado, "$.creadoEn");

        HttpResponse<String> respuesta = cambiarPrioridad(id, "CRITICA", admin);

        assertThat(respuesta.statusCode()).isEqualTo(200);
        assertThat(JsonPath.<String>read(respuesta.body(), "$.prioridad")).isEqualTo("CRITICA");
        Instant nuevoLimite = instante(respuesta, "$.fechaLimiteSla");
        assertThat(nuevoLimite).as("se cuenta desde la creación, no desde el cambio")
                .isCloseTo(creadoEn.plus(Duration.ofHours(4)), UN_MICROSEGUNDO);
        assertThat(limiteEnBase(id)).isEqualTo(nuevoLimite);
    }

    @Test
    void cp027SiElNuevoPlazoYaPasoElTicketQuedaVencidoYLoEncuentraElFiltro() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        Sesion ana = nuevaSesion("USUARIO");
        long id = numero(crearTicket(ana, "BAJA"), "$.id");
        // El ticket se creó hace 5 horas: con prioridad CRITICA (4 h) ya venció.
        moverCreacion(id, Instant.now().minus(Duration.ofHours(5)), Duration.ofHours(72));

        HttpResponse<String> respuesta = cambiarPrioridad(id, "CRITICA", admin);

        assertThat(respuesta.statusCode()).isEqualTo(200);
        assertThat(JsonPath.<Boolean>read(respuesta.body(), "$.slaVencido")).isTrue();
        assertThat(marca(id, "sla_vencido")).isTrue();
        assertThat(idsDelListado("?vencido=true", ana)).contains(id);
    }

    @ParameterizedTest
    @ValueSource(strings = {"USUARIO", "TECNICO"})
    void cp027SoloElAdminPuedeCambiarLaPrioridadYElPlazoNoCambia(String rol) throws Exception {
        Sesion ana = nuevaSesion("USUARIO");
        Sesion quien = "USUARIO".equals(rol) ? ana : nuevaSesion(rol);
        HttpResponse<String> creado = crearTicket(ana, "BAJA");
        long id = numero(creado, "$.id");

        HttpResponse<String> respuesta = cambiarPrioridad(id, "CRITICA", quien);

        assertThat(respuesta.statusCode()).isEqualTo(403);
        assertThat(tipoDeContenido(respuesta)).startsWith(PROBLEM_JSON);
        assertThat(limiteEnBase(id)).isCloseTo(instante(creado, "$.fechaLimiteSla"), UN_MICROSEGUNDO);
    }

    @Test
    void cp027CambiarLaPrioridadSinTokenResponde401() throws Exception {
        long id = nuevoTicket(nuevaSesion("USUARIO"));

        HttpResponse<String> respuesta = patch(TICKETS + "/" + id + "/prioridad",
                "{\"prioridad\":\"CRITICA\"}", null);

        assertThat(respuesta.statusCode()).isEqualTo(401);
    }

    @Test
    void cp028ElCalculoUsaLaTablaPoliticaSlaYNoValoresFijosEnElCodigo() throws Exception {
        jdbc.update("UPDATE politica_sla SET horas_resolucion = 10.5 WHERE prioridad = 'ALTA'");
        Sesion ana = nuevaSesion("USUARIO");

        HttpResponse<String> respuesta = crearTicket(ana, "ALTA");

        assertThat(respuesta.statusCode()).isEqualTo(201);
        assertThat(Duration.between(instante(respuesta, "$.creadoEn"), instante(respuesta, "$.fechaLimiteSla")))
                .as("10.5 h de la tabla, no las 24 h de la V3")
                .isEqualTo(Duration.ofMinutes(630));
    }

    @Test
    void lasPoliticasDeLaMigracionV3SonLasDelAnteproyecto() {
        assertThat(politicas.findAll()).hasSize(4);
        assertThat(horas("CRITICA")).isEqualByComparingTo("4");
        assertThat(horas("ALTA")).isEqualByComparingTo("24");
        assertThat(horas("MEDIA")).isEqualByComparingTo("48");
        assertThat(horas("BAJA")).isEqualByComparingTo("72");
    }

    // ------------------------------------------------ RF-11 Revisor de SLA

    @Test
    void cp029YCp032ElRevisorMarcaEnLaBaseLosVencidosYLosEnRiesgoYDejaLosQueVanEnTiempo()
            throws Exception {
        Sesion ana = nuevaSesion("USUARIO");
        Instant ahora = Instant.parse("2026-12-01T18:00:00Z");
        long vencido = ticketConPlazo(ana, ahora.minus(Duration.ofHours(30)), Duration.ofHours(24));
        long enRiesgo = ticketConPlazo(ana, ahora.minus(Duration.ofHours(20)), Duration.ofHours(24));
        long enTiempo = ticketConPlazo(ana, ahora.minus(Duration.ofHours(1)), Duration.ofHours(24));

        revisorEn(ahora).revisarTickets();

        assertThat(marca(vencido, "sla_vencido")).isTrue();
        assertThat(marca(vencido, "sla_en_riesgo")).isFalse();
        assertThat(marca(enRiesgo, "sla_vencido")).isFalse();
        assertThat(marca(enRiesgo, "sla_en_riesgo")).isTrue();
        assertThat(marca(enTiempo, "sla_vencido")).isFalse();
        assertThat(marca(enTiempo, "sla_en_riesgo")).isFalse();
    }

    @Test
    void cp029ElLimiteExactoNoEsVencidoYUnSegundoDespuesSi() throws Exception {
        Sesion ana = nuevaSesion("USUARIO");
        Instant creado = Instant.parse("2026-12-01T10:00:00Z");
        long id = ticketConPlazo(ana, creado, Duration.ofHours(4));
        Instant limite = creado.plus(Duration.ofHours(4));

        revisorEn(limite).revisarTickets();
        assertThat(marca(id, "sla_vencido")).as("en el segundo exacto del límite").isFalse();

        revisorEn(limite.plusSeconds(1)).revisarTickets();
        assertThat(marca(id, "sla_vencido")).as("un segundo después").isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"RESUELTO", "CERRADO", "CANCELADO"})
    void cp030ElRevisorNoMarcaTicketsTerminadosAunquePaseSuFecha(String estado) throws Exception {
        Sesion ana = nuevaSesion("USUARIO");
        Instant ahora = Instant.parse("2026-12-01T18:00:00Z");
        long id = ticketConPlazo(ana, ahora.minus(Duration.ofHours(100)), Duration.ofHours(24));
        jdbc.update("UPDATE ticket SET estado = ? WHERE id = ?", estado, id);

        revisorEn(ahora).revisarTickets();

        assertThat(marca(id, "sla_vencido")).isFalse();
        assertThat(marca(id, "sla_en_riesgo")).isFalse();
    }

    @Test
    void cp031ElOchentaPorCientoExactoEsEnRiesgoYUnSegundoAntesNo() throws Exception {
        Sesion ana = nuevaSesion("USUARIO");
        Instant creado = Instant.parse("2026-12-01T10:00:00Z");
        long id = ticketConPlazo(ana, creado, Duration.ofHours(10));
        Instant ochentaPorCiento = creado.plus(Duration.ofHours(8));

        revisorEn(ochentaPorCiento.minusSeconds(1)).revisarTickets();
        assertThat(marca(id, "sla_en_riesgo")).as("79.99 %").isFalse();

        revisorEn(ochentaPorCiento).revisarTickets();
        assertThat(marca(id, "sla_en_riesgo")).as("80 % exacto").isTrue();
    }

    @Test
    void cp032ElRevisorEsIdempotenteUnaSegundaCorridaNoVuelveAGuardarLosTickets() throws Exception {
        Sesion ana = nuevaSesion("USUARIO");
        Instant ahora = Instant.parse("2026-12-01T18:00:00Z");
        long enRiesgo = ticketConPlazo(ana, ahora.minus(Duration.ofHours(20)), Duration.ofHours(24));
        RevisorSlaJob revisor = revisorEn(ahora);

        revisor.revisarTickets();
        long versionTrasPrimera = version(enRiesgo);
        revisor.revisarTickets();

        assertThat(marca(enRiesgo, "sla_en_riesgo")).isTrue();
        assertThat(version(enRiesgo)).as("@Version sin cambios: no se volvió a guardar")
                .isEqualTo(versionTrasPrimera);
    }

    @Test
    void cp032UnTicketEnRiesgoQueDespuesVencePasaAVencidoYPierdeElRiesgo() throws Exception {
        Sesion ana = nuevaSesion("USUARIO");
        Instant creado = Instant.parse("2026-12-01T10:00:00Z");
        long id = ticketConPlazo(ana, creado, Duration.ofHours(24));

        revisorEn(creado.plus(Duration.ofHours(20))).revisarTickets();
        assertThat(marca(id, "sla_en_riesgo")).isTrue();

        revisorEn(creado.plus(Duration.ofHours(25))).revisarTickets();
        assertThat(marca(id, "sla_vencido")).isTrue();
        assertThat(marca(id, "sla_en_riesgo")).isFalse();
    }

    @Test
    void cp032ElTicketVencidoPorElRevisorSaleEnElListadoConVencidoTrue() throws Exception {
        Sesion ana = nuevaSesion("USUARIO");
        Instant ahora = Instant.now();
        long vencido = ticketConPlazo(ana, ahora.minus(Duration.ofHours(30)), Duration.ofHours(24));
        long enTiempo = nuevoTicket(ana);

        revisorEn(ahora).revisarTickets();

        assertThat(idsDelListado("?vencido=true", ana))
                .contains(vencido).doesNotContain(enTiempo);
        HttpResponse<String> detalle = detalle(vencido, ana);
        assertThat(JsonPath.<Boolean>read(detalle.body(), "$.ticket.slaVencido")).isTrue();
    }

    // --------------------------------------------------------- CP-033 UTC

    @Test
    void cp033LasFechasViajanEnUtcYSeGuardanSinDesfaseDeHoras() throws Exception {
        Sesion ana = nuevaSesion("USUARIO");
        Instant antes = Instant.now().minusSeconds(1);

        HttpResponse<String> respuesta = crearTicket(ana, "CRITICA");

        Instant despues = Instant.now().plusSeconds(1);
        String creadoEnTexto = JsonPath.read(respuesta.body(), "$.creadoEn");
        String limiteTexto = JsonPath.read(respuesta.body(), "$.fechaLimiteSla");
        assertThat(creadoEnTexto).as("ISO-8601 en UTC").endsWith("Z");
        assertThat(limiteTexto).endsWith("Z");

        Instant creadoEn = Instant.parse(creadoEnTexto);
        assertThat(creadoEn).as("sin el desfase de 6 h de America/Mexico_City").isBetween(antes, despues);

        long id = numero(respuesta, "$.id");
        String utcEnBase = jdbc.queryForObject(
                "SELECT to_char(creado_en AT TIME ZONE 'UTC', 'YYYY-MM-DD\"T\"HH24:MI:SS') FROM ticket WHERE id = ?",
                String.class, id);
        assertThat(utcEnBase).isEqualTo(creadoEn.atOffset(ZoneOffset.UTC).toLocalDateTime()
                .withNano(0).toString().substring(0, 19));
    }

    // ---------------------------------------------------------- utilidades

    private RevisorSlaJob revisorEn(Instant ahora) {
        return new RevisorSlaJob(tickets,
                new CalculadoraSla(Clock.fixed(ahora, ZoneOffset.UTC), politicas), eventos);
    }

    private HttpResponse<String> crearTicket(Sesion quien, String prioridad) throws Exception {
        return post(TICKETS, """
                {"titulo":"Proyector sin imagen","descripcion":"El proyector del aula 12 no enciende",
                 "categoria":"EQUIPO","prioridad":"%s"}
                """.formatted(prioridad), quien.token());
    }

    private HttpResponse<String> cambiarPrioridad(long id, String prioridad, Sesion quien) throws Exception {
        return patch(TICKETS + "/" + id + "/prioridad",
                "{\"prioridad\":\"" + prioridad + "\"}", quien.token());
    }

    /** Crea el ticket por la API y luego mueve en la base su creación y su plazo. */
    private long ticketConPlazo(Sesion quien, Instant creadoEn, Duration plazo) throws Exception {
        long id = nuevoTicket(quien);
        moverCreacion(id, creadoEn, plazo);
        return id;
    }

    private void moverCreacion(long id, Instant creadoEn, Duration plazo) {
        jdbc.update("UPDATE ticket SET creado_en = ?, fecha_limite_sla = ?, sla_vencido = false, "
                        + "sla_en_riesgo = false WHERE id = ?",
                Timestamp.from(creadoEn), Timestamp.from(creadoEn.plus(plazo)), id);
    }

    private boolean marca(long id, String columna) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT " + columna + " FROM ticket WHERE id = ?", Boolean.class, id));
    }

    private long version(long id) {
        return jdbc.queryForObject("SELECT version FROM ticket WHERE id = ?", Long.class, id);
    }

    private Instant limiteEnBase(long id) {
        return jdbc.queryForObject("SELECT fecha_limite_sla FROM ticket WHERE id = ?", Timestamp.class, id)
                .toInstant();
    }

    private BigDecimal horas(String prioridad) {
        return jdbc.queryForObject("SELECT horas_resolucion FROM politica_sla WHERE prioridad = ?",
                BigDecimal.class, prioridad);
    }

    /** Ids del listado; con un USUARIO solo salen sus propios tickets, así que no estorban los de otras pruebas. */
    private List<Long> idsDelListado(String filtros, Sesion quien) throws Exception {
        HttpResponse<String> respuesta = get(TICKETS + filtros, quien.token());
        assertThat(respuesta.statusCode()).isEqualTo(200);
        List<Number> ids = JsonPath.read(respuesta.body(), "$.contenido[*].id");
        return ids.stream().map(Number::longValue).toList();
    }

    private static Instant instante(HttpResponse<String> respuesta, String ruta) {
        return Instant.parse(JsonPath.<String>read(respuesta.body(), ruta));
    }
}
