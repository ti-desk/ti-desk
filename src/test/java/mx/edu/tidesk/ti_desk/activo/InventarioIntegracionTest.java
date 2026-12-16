package mx.edu.tidesk.ti_desk.activo;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.jayway.jsonpath.JsonPath;

import mx.edu.tidesk.ti_desk.ApiIntegracionTest;

/**
 * Pruebas de integración del inventario de activos (RF-13), con PostgreSQL real
 * y tokens del login real: alta, lista y detalle (PR #33) y, desde el PR #126, edición,
 * baja lógica y búsqueda por etiqueta o número de serie (CP-036 a CP-038 y CP-053 a CP-056).
 *
 * <p>Tres escenarios del backlog v1.1 no se cumplen hoy y sus pruebas están desactivadas con
 * el defecto que las bloquea: poner BAJA al editar debe responder 400 (CP-053, D-09) y el
 * listado debe ocultar las bajas salvo que se pidan (CP-055, D-08). Se activan al corregirlos.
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

    // ------------------------------------------------- CP-036 Edición

    @Test
    void cp036ElAdminEditaUnActivoYLosCambiosSeGuardan() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        Sesion responsable = nuevaSesion("TECNICO");
        String etiqueta = etiquetaNueva();
        long id = crearActivo(etiqueta, admin);

        HttpResponse<String> respuesta = put(ACTIVOS + "/" + id, """
                {"etiquetaInventario":"%s","tipo":"LAPTOP","marca":"Lenovo","modelo":"ThinkPad E14",
                 "ubicacion":"Edificio B, aula 3","responsableId":%d}
                """.formatted(etiqueta, responsable.id()), admin.token());

        assertThat(respuesta.statusCode()).isEqualTo(200);
        assertThat(JsonPath.<String>read(respuesta.body(), "$.ubicacion")).isEqualTo("Edificio B, aula 3");
        assertThat(numero(respuesta, "$.responsableId")).isEqualTo(responsable.id());
        assertThat(JsonPath.<String>read(respuesta.body(), "$.estado")).isEqualTo("ACTIVO");
        assertThat(jdbc.queryForMap(
                "SELECT marca, modelo, ubicacion, responsable_id, estado FROM activo WHERE id = ?", id))
                .containsEntry("marca", "Lenovo")
                .containsEntry("modelo", "ThinkPad E14")
                .containsEntry("ubicacion", "Edificio B, aula 3")
                .containsEntry("responsable_id", responsable.id())
                .containsEntry("estado", "ACTIVO");
    }

    @Test
    void cp036AlEditarSePuedeConservarLaMismaEtiqueta() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        String etiqueta = etiquetaNueva();
        long id = crearActivo(etiqueta, admin);

        HttpResponse<String> respuesta = put(ACTIVOS + "/" + id, """
                {"etiquetaInventario":"%s","tipo":"IMPRESORA","ubicacion":"Bodega"}
                """.formatted(etiqueta), admin.token());

        assertThat(respuesta.statusCode()).as("la misma etiqueta del propio activo no es un duplicado")
                .isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT tipo FROM activo WHERE id = ?", String.class, id))
                .isEqualTo("IMPRESORA");
    }

    @Test
    void cp035UnaEtiquetaDeOtroActivoAlEditarResponde409YNoCambiaNada() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        String etiquetaDelPrimero = etiquetaNueva();
        long primero = crearActivo(etiquetaDelPrimero, admin);
        String etiquetaDelSegundo = etiquetaNueva();
        crearActivo(etiquetaDelSegundo, admin);

        HttpResponse<String> respuesta = put(ACTIVOS + "/" + primero, """
                {"etiquetaInventario":"%s","tipo":"LAPTOP","marca":"Cambiada"}
                """.formatted(etiquetaDelSegundo), admin.token());

        assertThat(respuesta.statusCode()).isEqualTo(409);
        assertThat(tipoDeContenido(respuesta)).startsWith(PROBLEM_JSON);
        assertThat(jdbc.queryForMap("SELECT etiqueta_inventario, marca FROM activo WHERE id = ?", primero))
                .containsEntry("etiqueta_inventario", etiquetaDelPrimero)
                .containsEntry("marca", null);
    }

    @Test
    void cp036EditarUnActivoQueNoExisteResponde404() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");

        HttpResponse<String> respuesta = put(ACTIVOS + "/999999", """
                {"etiquetaInventario":"%s","tipo":"LAPTOP"}
                """.formatted(etiquetaNueva()), admin.token());

        assertThat(respuesta.statusCode()).isEqualTo(404);
        assertThat(tipoDeContenido(respuesta)).startsWith(PROBLEM_JSON);
    }

    @Test
    void cp051LaEdicionConDatosInvalidosResponde400ConElCampoYNoCambiaNada() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        String etiqueta = etiquetaNueva();
        long id = crearActivo(etiqueta, admin);

        HttpResponse<String> respuesta = put(ACTIVOS + "/" + id,
                "{\"etiquetaInventario\":\"  \",\"tipo\":\"LAPTOP\",\"marca\":\"Cambiada\"}", admin.token());

        assertThat(respuesta.statusCode()).isEqualTo(400);
        assertThat(tipoDeContenido(respuesta)).startsWith(PROBLEM_JSON);
        assertThat(JsonPath.<String>read(respuesta.body(), "$.errores.etiquetaInventario")).isNotBlank();
        assertThat(jdbc.queryForMap("SELECT etiqueta_inventario, marca FROM activo WHERE id = ?", id))
                .containsEntry("etiqueta_inventario", etiqueta)
                .containsEntry("marca", null);
    }

    @Test
    void cp052EditarConUnResponsableQueNoExisteResponde404YNoCambiaNada() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        String etiqueta = etiquetaNueva();
        long id = crearActivo(etiqueta, admin);

        HttpResponse<String> respuesta = put(ACTIVOS + "/" + id, """
                {"etiquetaInventario":"%s","tipo":"LAPTOP","marca":"Cambiada","responsableId":999999}
                """.formatted(etiqueta), admin.token());

        assertThat(respuesta.statusCode()).isEqualTo(404);
        assertThat(tipoDeContenido(respuesta)).startsWith(PROBLEM_JSON);
        assertThat(jdbc.queryForMap("SELECT marca, responsable_id FROM activo WHERE id = ?", id))
                .as("la transacción se deshace: ningún cambio queda guardado")
                .containsEntry("marca", null)
                .containsEntry("responsable_id", null);
    }

    // ------------------------------------------------- CP-037 Baja lógica

    @Test
    void cp037LaBajaConservaElActivoEnEstadoBajaYNoPierdeSusTickets() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        long id = activoNuevo();
        HttpResponse<String> ticket = post(TICKETS, """
                {"titulo":"El equipo se apaga solo","descripcion":"Se apaga cada hora",
                 "categoria":"EQUIPO","prioridad":"MEDIA","activoId":%d}
                """.formatted(id), nuevaSesion("USUARIO").token());
        assertThat(ticket.statusCode()).isEqualTo(201);
        long ticketId = numero(ticket, "$.id");

        HttpResponse<String> baja = delete(ACTIVOS + "/" + id, admin.token());

        assertThat(baja.statusCode()).isEqualTo(204);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM activo WHERE id = ?", Integer.class, id))
                .as("el registro no se borra").isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT estado FROM activo WHERE id = ?", String.class, id))
                .isEqualTo("BAJA");
        assertThat(jdbc.queryForObject("SELECT activo_id FROM ticket WHERE id = ?", Long.class, ticketId))
                .as("el historial de tickets del activo se conserva").isEqualTo(id);
        HttpResponse<String> detalle = get(ACTIVOS + "/" + id, admin.token());
        assertThat(detalle.statusCode()).isEqualTo(200);
        assertThat(JsonPath.<String>read(detalle.body(), "$.estado")).isEqualTo("BAJA");
    }

    // ------------------------------------------ CP-054 Baja de un inexistente

    @Test
    void cp054DarDeBajaUnActivoQueNoExisteResponde404ConProblemJson() throws Exception {
        HttpResponse<String> respuesta = delete(ACTIVOS + "/999999", nuevaSesion("ADMIN").token());

        assertThat(respuesta.statusCode()).isEqualTo(404);
        assertThat(tipoDeContenido(respuesta)).startsWith(PROBLEM_JSON);
    }

    // -------------------- CP-042 Sin permiso para editar ni dar de baja

    @Test
    void cp042ElTecnicoYElUsuarioNoPuedenEditarNiDarDeBajaYNoCambiaNada() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        String etiqueta = etiquetaNueva();
        long id = crearActivo(etiqueta, admin);

        for (String rol : List.of("TECNICO", "USUARIO")) {
            Sesion sesion = nuevaSesion(rol);

            HttpResponse<String> edicion = put(ACTIVOS + "/" + id, """
                    {"etiquetaInventario":"%s","tipo":"LAPTOP","marca":"Cambiada"}
                    """.formatted(etiqueta), sesion.token());
            HttpResponse<String> baja = delete(ACTIVOS + "/" + id, sesion.token());

            assertThat(edicion.statusCode()).as("PUT como " + rol).isEqualTo(403);
            assertThat(tipoDeContenido(edicion)).startsWith(PROBLEM_JSON);
            assertThat(baja.statusCode()).as("DELETE como " + rol).isEqualTo(403);
            assertThat(tipoDeContenido(baja)).startsWith(PROBLEM_JSON);
        }
        assertThat(jdbc.queryForMap("SELECT estado, marca FROM activo WHERE id = ?", id))
                .containsEntry("estado", "ACTIVO")
                .containsEntry("marca", null);
    }

    // ------------------------------------------------- CP-038 Búsqueda

    @Test
    void cp038LaBusquedaPorEtiquetaDevuelveSoloLosQueCoincidenSinImportarMayusculas() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        String clave = claveUnica();
        long uno = crearActivo("BUSCA-" + clave + "-1", admin);
        long dos = crearActivo("BUSCA-" + clave + "-2", admin);
        crearActivo(etiquetaNueva(), admin);

        HttpResponse<String> respuesta = get(ACTIVOS + "?etiqueta=busca-" + clave.toLowerCase(),
                nuevaSesion("TECNICO").token());

        assertThat(respuesta.statusCode()).isEqualTo(200);
        assertThat(ids(respuesta)).containsExactlyInAnyOrder(uno, dos);
        assertThat(ids(get(ACTIVOS + "?etiqueta=BUSCA-" + clave + "-2", admin.token()))).containsExactly(dos);
    }

    @Test
    void cp038LaBusquedaPorNumeroDeSerieDevuelveSoloElQueCoincide() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        String serie = "SN-" + claveUnica();
        long buscado = numero(post(ACTIVOS, """
                {"etiquetaInventario":"%s","tipo":"SWITCH","numeroSerie":"%s"}
                """.formatted(etiquetaNueva(), serie), admin.token()), "$.id");
        crearActivo(etiquetaNueva(), admin);

        HttpResponse<String> respuesta = get(ACTIVOS + "?serie=" + serie, admin.token());

        assertThat(respuesta.statusCode()).isEqualTo(200);
        assertThat(ids(respuesta)).containsExactly(buscado);
    }

    @Test
    void cp038AlBuscarPorEtiquetaYSerieSeExigenLasDosCondiciones() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        String clave = claveUnica();
        long coincide = numero(post(ACTIVOS, """
                {"etiquetaInventario":"BUSCA-%s-A","tipo":"LAPTOP","numeroSerie":"SN-%s-A"}
                """.formatted(clave, clave), admin.token()), "$.id");
        post(ACTIVOS, """
                {"etiquetaInventario":"BUSCA-%s-B","tipo":"LAPTOP","numeroSerie":"SN-%s-B"}
                """.formatted(clave, clave), admin.token());

        HttpResponse<String> respuesta = get(
                ACTIVOS + "?etiqueta=BUSCA-" + clave + "&serie=SN-" + clave + "-A", admin.token());

        assertThat(ids(respuesta)).containsExactly(coincide);
    }

    // ------------------------------------------- CP-056 Búsqueda sin resultados

    @Test
    void cp056UnaBusquedaSinCoincidenciasResponde200ConLaListaVacia() throws Exception {
        HttpResponse<String> respuesta = get(ACTIVOS + "?etiqueta=NO-EXISTE-" + claveUnica(),
                nuevaSesion("ADMIN").token());

        assertThat(respuesta.statusCode()).isEqualTo(200);
        assertThat(ids(respuesta)).isEmpty();
    }

    // ---------- Escenarios del backlog que hoy no se cumplen (pruebas desactivadas)

    @Test
    @Disabled("D-09: hoy el PUT ignora el campo estado y responde 200; HU-09b pide 400 con el aviso de usar la baja")
    void cp053PonerElEstadoBajaAlEditarResponde400YElActivoSigueActivo() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        String etiqueta = etiquetaNueva();
        long id = crearActivo(etiqueta, admin);

        HttpResponse<String> respuesta = put(ACTIVOS + "/" + id, """
                {"etiquetaInventario":"%s","tipo":"LAPTOP","estado":"BAJA"}
                """.formatted(etiqueta), admin.token());

        assertThat(respuesta.statusCode()).isEqualTo(400);
        assertThat(tipoDeContenido(respuesta)).startsWith(PROBLEM_JSON);
        assertThat(jdbc.queryForObject("SELECT estado FROM activo WHERE id = ?", String.class, id))
                .isEqualTo("ACTIVO");
    }

    @Test
    void cp053AlEditarNuncaSePuedeDejarUnActivoEnBajaAunqueSeEnvieElEstado() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        String etiqueta = etiquetaNueva();
        long id = crearActivo(etiqueta, admin);

        HttpResponse<String> respuesta = put(ACTIVOS + "/" + id, """
                {"etiquetaInventario":"%s","tipo":"LAPTOP","estado":"BAJA"}
                """.formatted(etiqueta), admin.token());

        assertThat(respuesta.statusCode()).as("hoy 200 (se ignora); cuando se corrija D-09, 400")
                .isIn(200, 400);
        assertThat(jdbc.queryForObject("SELECT estado FROM activo WHERE id = ?", String.class, id))
                .as("la baja solo se hace con DELETE").isEqualTo("ACTIVO");
    }

    @Test
    @Disabled("D-08: hoy el listado devuelve también los activos en BAJA y no existe la opción de incluirlos")
    void cp055ElListadoSinFiltrosOcultaLasBajasYConIncluirBajasLasMuestra() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        long id = activoNuevo();
        assertThat(delete(ACTIVOS + "/" + id, admin.token()).statusCode()).isEqualTo(204);

        assertThat(ids(get(ACTIVOS, admin.token()))).doesNotContain(id);
        assertThat(ids(get(ACTIVOS + "?incluirBajas=true", admin.token()))).contains(id);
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

    private long crearActivo(String etiqueta, Sesion admin) throws Exception {
        HttpResponse<String> respuesta = post(ACTIVOS,
                "{\"etiquetaInventario\":\"" + etiqueta + "\",\"tipo\":\"LAPTOP\"}", admin.token());
        assertThat(respuesta.statusCode()).isEqualTo(201);
        return numero(respuesta, "$.id");
    }

    /** Ocho caracteres en mayúsculas, para que las búsquedas no choquen con otras pruebas. */
    private static String claveUnica() {
        return UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private int totalDeActivos() {
        return jdbc.queryForObject("SELECT count(*) FROM activo", Integer.class);
    }

    private static List<Long> ids(HttpResponse<String> respuesta) {
        List<Number> valores = JsonPath.read(respuesta.body(), "$[*].id");
        return valores.stream().map(Number::longValue).toList();
    }
}
