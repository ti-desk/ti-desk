package mx.edu.tidesk.ti_desk.activo;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.jayway.jsonpath.JsonPath;

import mx.edu.tidesk.ti_desk.ApiIntegracionTest;

/**
 * Pruebas de integración del inventario de activos (RF-13), con PostgreSQL real
 * y tokens del login real, para lo que entró a main con el PR #33: alta, lista y detalle.
 *
 * <p>La edición, la baja lógica y la búsqueda por etiqueta o número de serie (CP-036 a
 * CP-038 y CP-053 a CP-056) todavía no existen en la API; se agregan cuando se implementen.
 */
class InventarioIntegracionTest extends ApiIntegracionTest {

    private static final String ACTIVOS = "/api/v1/activos";

    // ------------------------------------------------------- CP-034 Alta

    @Test
    void cp034ElAdminDaDeAltaUnActivoQueNaceActivoYSeGuarda() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        Sesion responsable = nuevaSesion("TECNICO");
        String etiqueta = etiquetaNueva();

        HttpResponse<String> respuesta = post(ACTIVOS, """
                {"etiquetaInventario":"%s","tipo":"LAPTOP","marca":"Dell","modelo":"Latitude 5440",
                 "numeroSerie":"SN-%s","ubicacion":"Edificio B, aula 12",
                 "fechaAdquisicion":"2025-08-15","responsableId":%d}
                """.formatted(etiqueta, etiqueta, responsable.id()), admin.token());

        assertThat(respuesta.statusCode()).isEqualTo(201);
        long id = numero(respuesta, "$.id");
        assertThat(respuesta.headers().firstValue("Location"))
                .hasValueSatisfying(ubicacion -> assertThat(ubicacion).endsWith(ACTIVOS + "/" + id));
        assertThat(JsonPath.<String>read(respuesta.body(), "$.etiquetaInventario")).isEqualTo(etiqueta);
        assertThat(JsonPath.<String>read(respuesta.body(), "$.estado")).isEqualTo("ACTIVO");
        assertThat(numero(respuesta, "$.responsableId")).isEqualTo(responsable.id());

        assertThat(jdbc.queryForObject(
                "SELECT estado || '|' || tipo || '|' || fecha_adquisicion FROM activo WHERE id = ?",
                String.class, id)).isEqualTo("ACTIVO|LAPTOP|2025-08-15");
        assertThat(respuesta.body()).as("del responsable solo sale su id")
                .doesNotContain("passwordHash").doesNotContain("@unistmo.edu.mx");
    }

    @Test
    void cp034ElEstadoNoSeEligeAlCrearSiempreNaceActivo() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");

        HttpResponse<String> respuesta = post(ACTIVOS, """
                {"etiquetaInventario":"%s","tipo":"IMPRESORA","estado":"BAJA"}
                """.formatted(etiquetaNueva()), admin.token());

        assertThat(respuesta.statusCode()).isEqualTo(201);
        assertThat(JsonPath.<String>read(respuesta.body(), "$.estado")).isEqualTo("ACTIVO");
    }

    @Test
    void cp034SeAceptanTodosLosTiposDelCatalogoIncluidoServidor() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");

        for (String tipo : List.of("LAPTOP", "ESCRITORIO", "IMPRESORA", "SWITCH", "ACCESS_POINT",
                "PROYECTOR", "SERVIDOR", "OTRO")) {
            HttpResponse<String> respuesta = post(ACTIVOS, """
                    {"etiquetaInventario":"%s","tipo":"%s"}
                    """.formatted(etiquetaNueva(), tipo), admin.token());
            assertThat(respuesta.statusCode()).as(tipo).isEqualTo(201);
        }
    }

    // ---------------------------------------------- CP-035 Etiqueta duplicada

    @Test
    void cp035UnaEtiquetaRepetidaResponde409ConProblemJsonYNoCreaOtroActivo() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        String etiqueta = etiquetaNueva();
        String cuerpo = "{\"etiquetaInventario\":\"" + etiqueta + "\",\"tipo\":\"LAPTOP\"}";
        assertThat(post(ACTIVOS, cuerpo, admin.token()).statusCode()).isEqualTo(201);

        HttpResponse<String> repetido = post(ACTIVOS, cuerpo, admin.token());

        assertThat(repetido.statusCode()).isEqualTo(409);
        assertThat(tipoDeContenido(repetido)).startsWith(PROBLEM_JSON);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM activo WHERE etiqueta_inventario = ?",
                Integer.class, etiqueta)).isEqualTo(1);
    }

    @Test
    void cp035LaEtiquetaRepetidaSeDetectaSinImportarMayusculasYMinusculas() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        String etiqueta = etiquetaNueva();
        assertThat(post(ACTIVOS, "{\"etiquetaInventario\":\"" + etiqueta + "\",\"tipo\":\"LAPTOP\"}",
                admin.token()).statusCode()).isEqualTo(201);

        HttpResponse<String> repetido = post(ACTIVOS,
                "{\"etiquetaInventario\":\"" + etiqueta.toLowerCase() + "\",\"tipo\":\"LAPTOP\"}",
                admin.token());

        assertThat(repetido.statusCode()).isEqualTo(409);
        assertThat(tipoDeContenido(repetido)).startsWith(PROBLEM_JSON);
    }

    // ------------------------------------------- CP-051 Datos inválidos

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
        "etiqueta vacía               | {\"etiquetaInventario\":\"  \",\"tipo\":\"LAPTOP\"}                          | etiquetaInventario",
        "sin tipo                      | {\"etiquetaInventario\":\"ETQ-SIN-TIPO\"}                                   | tipo",
        "etiqueta de más de 40         | {\"etiquetaInventario\":\"ETQ-1234567890-1234567890-1234567890-XXXX\",\"tipo\":\"LAPTOP\"} | etiquetaInventario",
        "fecha de adquisición futura   | {\"etiquetaInventario\":\"ETQ-FUTURA\",\"tipo\":\"LAPTOP\",\"fechaAdquisicion\":\"2999-01-01\"} | fechaAdquisicion"})
    void cp051DatosInvalidosResponden400ConElCampoYNoGuardanNada(String caso, String cuerpo, String campo)
            throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        int antes = totalDeActivos();

        HttpResponse<String> respuesta = post(ACTIVOS, cuerpo, admin.token());

        assertThat(respuesta.statusCode()).isEqualTo(400);
        assertThat(tipoDeContenido(respuesta)).startsWith(PROBLEM_JSON);
        assertThat(JsonPath.<String>read(respuesta.body(), "$.errores." + campo)).isNotBlank();
        assertThat(totalDeActivos()).isEqualTo(antes);
    }

    @Test
    void cp051UnTipoFueraDelCatalogoResponde400() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");

        HttpResponse<String> respuesta = post(ACTIVOS,
                "{\"etiquetaInventario\":\"" + etiquetaNueva() + "\",\"tipo\":\"TOSTADOR\"}", admin.token());

        assertThat(respuesta.statusCode()).isEqualTo(400);
        assertThat(tipoDeContenido(respuesta)).startsWith(PROBLEM_JSON);
    }

    @Test
    void cp051HoyEsFechaDeAdquisicionValida() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");

        HttpResponse<String> respuesta = post(ACTIVOS, """
                {"etiquetaInventario":"%s","tipo":"SWITCH","fechaAdquisicion":"%s"}
                """.formatted(etiquetaNueva(), LocalDate.now()), admin.token());

        assertThat(respuesta.statusCode()).isEqualTo(201);
    }

    // -------------------------------------- CP-052 Responsable inexistente

    @Test
    void cp052UnResponsableQueNoExisteResponde404YNoGuardaElActivo() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        String etiqueta = etiquetaNueva();

        HttpResponse<String> respuesta = post(ACTIVOS, """
                {"etiquetaInventario":"%s","tipo":"PROYECTOR","responsableId":999999}
                """.formatted(etiqueta), admin.token());

        assertThat(respuesta.statusCode()).isEqualTo(404);
        assertThat(tipoDeContenido(respuesta)).startsWith(PROBLEM_JSON);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM activo WHERE etiqueta_inventario = ?",
                Integer.class, etiqueta)).isZero();
    }

    // ------------------------------------- CP-039 y CP-042 Permisos por rol

    @Test
    void cp039ElTecnicoConsultaLaListaYElDetalleEnModoLectura() throws Exception {
        long id = activoNuevo();
        Sesion tecnico = nuevaSesion("TECNICO");

        HttpResponse<String> lista = get(ACTIVOS, tecnico.token());
        HttpResponse<String> detalle = get(ACTIVOS + "/" + id, tecnico.token());

        assertThat(lista.statusCode()).isEqualTo(200);
        assertThat(ids(lista)).contains(id);
        assertThat(detalle.statusCode()).isEqualTo(200);
        assertThat(numero(detalle, "$.id")).isEqualTo(id);
    }

    @Test
    void cp039ElTecnicoNoPuedeDarDeAltaYNoSeGuardaNada() throws Exception {
        Sesion tecnico = nuevaSesion("TECNICO");
        String etiqueta = etiquetaNueva();

        HttpResponse<String> respuesta = post(ACTIVOS,
                "{\"etiquetaInventario\":\"" + etiqueta + "\",\"tipo\":\"LAPTOP\"}", tecnico.token());

        assertThat(respuesta.statusCode()).isEqualTo(403);
        assertThat(tipoDeContenido(respuesta)).startsWith(PROBLEM_JSON);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM activo WHERE etiqueta_inventario = ?",
                Integer.class, etiqueta)).isZero();
    }

    @Test
    void cp042ElUsuarioNoVeNiAdministraElInventario() throws Exception {
        long id = activoNuevo();
        Sesion usuario = nuevaSesion("USUARIO");

        assertThat(get(ACTIVOS, usuario.token()).statusCode()).isEqualTo(403);
        assertThat(get(ACTIVOS + "/" + id, usuario.token()).statusCode()).isEqualTo(403);
        assertThat(post(ACTIVOS, "{\"etiquetaInventario\":\"" + etiquetaNueva() + "\",\"tipo\":\"LAPTOP\"}",
                usuario.token()).statusCode()).isEqualTo(403);
    }

    // ------------------------------------- CP-057 Detalle de un inexistente

    @Test
    void cp057ElDetalleDeUnActivoQueNoExisteResponde404ConProblemJson() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");

        HttpResponse<String> respuesta = get(ACTIVOS + "/999999", admin.token());

        assertThat(respuesta.statusCode()).isEqualTo(404);
        assertThat(tipoDeContenido(respuesta)).startsWith(PROBLEM_JSON);
    }

    // ----------------------------------- Lista y vínculo con los tickets

    @Test
    void laListaIncluyeLosActivosOrdenadosPorId() throws Exception {
        long primero = activoNuevo();
        long segundo = activoNuevo();

        List<Long> ids = ids(get(ACTIVOS, nuevaSesion("ADMIN").token()));

        assertThat(ids).contains(primero, segundo).isSorted();
    }

    @Test
    void cp040UnTicketSeVinculaAUnActivoDadoDeAltaPorLaApi() throws Exception {
        long activo = activoNuevo();
        Sesion ana = nuevaSesion("USUARIO");

        HttpResponse<String> ticket = post(TICKETS, """
                {"titulo":"La laptop no enciende","descripcion":"No prende desde la mañana",
                 "categoria":"EQUIPO","prioridad":"ALTA","activoId":%d}
                """.formatted(activo), ana.token());

        assertThat(ticket.statusCode()).isEqualTo(201);
        assertThat(numero(ticket, "$.activoId")).isEqualTo(activo);
        assertThat(jdbc.queryForObject("SELECT activo_id FROM ticket WHERE id = ?", Long.class,
                numero(ticket, "$.id"))).isEqualTo(activo);
    }

    // ---------------------------------------------------------- utilidades

    private static String etiquetaNueva() {
        return "TID-PRB-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private long activoNuevo() throws Exception {
        HttpResponse<String> respuesta = post(ACTIVOS,
                "{\"etiquetaInventario\":\"" + etiquetaNueva() + "\",\"tipo\":\"ESCRITORIO\"}",
                nuevaSesion("ADMIN").token());
        assertThat(respuesta.statusCode()).isEqualTo(201);
        return numero(respuesta, "$.id");
    }

    private int totalDeActivos() {
        return jdbc.queryForObject("SELECT count(*) FROM activo", Integer.class);
    }

    private static List<Long> ids(HttpResponse<String> respuesta) {
        List<Number> valores = JsonPath.read(respuesta.body(), "$[*].id");
        return valores.stream().map(Number::longValue).toList();
    }
}
