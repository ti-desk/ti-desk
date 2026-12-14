package mx.edu.tidesk.ti_desk;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.jayway.jsonpath.JsonPath;

/**
 * Prueba de integración de punta a punta del MVP (Sprint 3): un caso real de la mesa
 * de ayuda recorrido solo con la API pública, PostgreSQL real y tokens del login real.
 *
 * <p>Registro y login (RF-01, RF-02) → el ADMIN convierte a un usuario en técnico (RF-03)
 * → la solicitante crea el ticket con su SLA (RF-04, RF-10) → el técnico lo ve en su
 * listado (RF-05) y se lo autoasigna (RF-06) → comentarios públicos e internos (RF-07)
 * → el técnico lo trabaja, lo pone en espera y lo resuelve, y la solicitante confirma el
 * cierre (RF-08) → el historial y los comentarios cuentan la historia completa.
 *
 * <p>A diferencia de las otras pruebas de API, la solicitante y el técnico se registran e
 * inician sesión por la API, y el rol de TECNICO lo asigna el ADMIN con PATCH /usuarios.
 * El único atajo es el propio ADMIN: {@code nuevaSesion("ADMIN")} registra un usuario y le
 * cambia el rol en la base, porque el registro siempre crea USUARIO.
 */
class FlujoCompletoIntegracionTest extends ApiIntegracionTest {

    private static final String CONTRASENA = "Segura#2026";

    @Test
    void flujoCompletoDeUnTicketDesdeElRegistroHastaElCierre() throws Exception {
        // 1. RF-01 y RF-02: la solicitante y el futuro técnico se registran e inician sesión.
        String correoAna = correoNuevo("ana");
        String correoBeto = correoNuevo("beto");
        long anaId = registrar("Ana López", correoAna);
        long betoId = registrar("Beto Ruiz", correoBeto);
        String ana = login(correoAna);

        HttpResponse<String> perfil = get("/api/v1/usuarios/me", ana);
        assertThat(perfil.statusCode()).isEqualTo(200);
        assertThat(JsonPath.<String>read(perfil.body(), "$.rol")).isEqualTo("USUARIO");
        assertThat(perfil.body()).doesNotContain(CONTRASENA).doesNotContainIgnoringCase("hash");

        // 2. RF-03: el ADMIN convierte a Beto en técnico. Por el ADR-003 el rol se lee de la base
        //    en cada petición, así que aplica desde su siguiente petición (lo comprueba la
        //    segunda prueba de esta clase); aquí Beto inicia sesión después del cambio.
        Sesion admin = nuevaSesion("ADMIN");
        HttpResponse<String> cambioRol = patch("/api/v1/usuarios/" + betoId,
                "{\"rol\":\"TECNICO\"}", admin.token());
        assertThat(cambioRol.statusCode()).isEqualTo(200);
        assertThat(JsonPath.<String>read(cambioRol.body(), "$.rol")).isEqualTo("TECNICO");
        String beto = login(correoBeto);
        Sesion sesionAna = new Sesion(anaId, ana);
        Sesion sesionBeto = new Sesion(betoId, beto);

        // 3. RF-04 y RF-10: Ana crea el ticket; nace ABIERTO, con folio y fecha límite de SLA.
        HttpResponse<String> creado = post(TICKETS, """
                {"titulo":"No imprime la impresora del piso 2",
                 "descripcion":"Sale atascada la hoja desde la mañana",
                 "categoria":"EQUIPO","prioridad":"MEDIA"}
                """, ana);
        assertThat(creado.statusCode()).isEqualTo(201);
        long id = numero(creado, "$.id");
        assertThat(creado.headers().firstValue("Location")).hasValueSatisfying(
                ubicacion -> assertThat(ubicacion).endsWith(TICKETS + "/" + id));
        assertThat(JsonPath.<String>read(creado.body(), "$.folio")).matches("TID-\\d{4}-\\d{5}");
        assertThat(JsonPath.<String>read(creado.body(), "$.estado")).isEqualTo("ABIERTO");
        assertThat(numero(creado, "$.solicitanteId")).isEqualTo(anaId);
        Instant creadoEn = Instant.parse(JsonPath.read(creado.body(), "$.creadoEn"));
        Instant limite = Instant.parse(JsonPath.read(creado.body(), "$.fechaLimiteSla"));
        assertThat(Duration.between(creadoEn, limite)).as("MEDIA: 48 h").isEqualTo(Duration.ofHours(48));

        // 4. RF-05: el técnico ve el ticket sin asignar en su listado y se lo autoasigna (RF-06).
        assertThat(idsDelListado("?estado=ABIERTO&size=100&sort=creadoEn,desc", beto)).contains(id);
        HttpResponse<String> asignado = patch(TICKETS + "/" + id + "/asignacion", "{}", beto);
        assertThat(asignado.statusCode()).isEqualTo(200);
        assertThat(JsonPath.<String>read(asignado.body(), "$.estado")).isEqualTo("ASIGNADO");
        assertThat(numero(asignado, "$.tecnicoId")).isEqualTo(betoId);

        // 5. RF-07: comentario público de Ana, interno y público del técnico.
        assertThat(comentar(id, "Es la impresora HP del pasillo", false, ana)).isEqualTo(201);
        assertThat(comentar(id, "Revisar el rodillo; posible pieza a cambiar", true, beto)).isEqualTo(201);
        assertThat(comentar(id, "Voy en camino a revisarla", false, beto)).isEqualTo(201);

        // 6. RF-08: el técnico la trabaja, la pone en espera, Ana responde y el técnico la resuelve.
        assertThat(estado(id, "EN_PROCESO", null, sesionBeto)).isEqualTo(200);
        assertThat(estado(id, "EN_ESPERA", "Esperando el rodillo de repuesto", sesionBeto)).isEqualTo(200);
        assertThat(estado(id, "EN_PROCESO", "Ya llegó la pieza", sesionAna)).isEqualTo(200);
        assertThat(estado(id, "RESUELTO", "Se cambió el rodillo", sesionBeto)).isEqualTo(200);

        // 7. Solo la solicitante confirma el cierre; el técnico no puede cerrarlo.
        HttpResponse<String> cierreDelTecnico = cambiarEstado(id, "CERRADO", null, sesionBeto);
        assertThat(cierreDelTecnico.statusCode()).isEqualTo(403);
        assertThat(estado(id, "CERRADO", "Ya imprime bien, gracias", sesionAna)).isEqualTo(200);

        // 8. El detalle cuenta la historia completa, con quién hizo cada cambio.
        HttpResponse<String> detalle = get(TICKETS + "/" + id, ana);
        assertThat(detalle.statusCode()).isEqualTo(200);
        assertThat(JsonPath.<String>read(detalle.body(), "$.ticket.estado")).isEqualTo("CERRADO");
        assertThat(JsonPath.<List<String>>read(detalle.body(), "$.historial[*].estadoNuevo"))
                .containsExactly("ABIERTO", "ASIGNADO", "EN_PROCESO", "EN_ESPERA",
                        "EN_PROCESO", "RESUELTO", "CERRADO");
        assertThat(ids(detalle, "$.historial[*].usuarioId"))
                .containsExactly(anaId, betoId, betoId, betoId, anaId, betoId, anaId);
        assertThat(JsonPath.<List<String>>read(detalle.body(), "$.historial[*].motivo"))
                .contains("Esperando el rodillo de repuesto", "Se cambió el rodillo",
                        "Ya imprime bien, gracias");

        // La solicitante no ve el comentario interno; el técnico sí.
        assertThat(JsonPath.<List<String>>read(detalle.body(), "$.comentarios[*].texto"))
                .containsExactly("Es la impresora HP del pasillo", "Voy en camino a revisarla");
        HttpResponse<String> comentariosTecnico = get(TICKETS + "/" + id + "/comentarios", beto);
        assertThat(JsonPath.<List<String>>read(comentariosTecnico.body(), "$[*].texto"))
                .containsExactly("Es la impresora HP del pasillo",
                        "Revisar el rodillo; posible pieza a cambiar", "Voy en camino a revisarla");

        // 9. CERRADO es final: ni el ADMIN puede reabrirlo, y no cambia nada.
        HttpResponse<String> reabrir = cambiarEstado(id, "EN_PROCESO", null, admin);
        assertThat(reabrir.statusCode()).isEqualTo(409);
        assertThat(tipoDeContenido(reabrir)).startsWith(PROBLEM_JSON);
        assertThat(estadoEnBase(id)).isEqualTo("CERRADO");
        assertThat(historialDe(id, admin)).hasSize(7);

        // Las fechas del ciclo de vida quedaron guardadas en orden.
        assertThat(jdbc.queryForObject("""
                SELECT asignado_en >= creado_en AND resuelto_en >= asignado_en
                       AND cerrado_en >= resuelto_en
                FROM ticket WHERE id = ?""", Boolean.class, id)).isTrue();
    }

    @Test
    void unTokenDeAntesDelCambioDeRolYaTraeElRolNuevo() throws Exception {
        // ADR-003: el token no lleva el rol; el filtro lo lee de la base en cada petición.
        String correo = correoNuevo("carla");
        long carlaId = registrar("Carla Pérez", correo);
        String tokenViejo = login(correo);
        Sesion admin = nuevaSesion("ADMIN");
        long ticketAjeno = nuevoTicket(nuevaSesion("USUARIO"));

        assertThat(get(TICKETS + "/" + ticketAjeno, tokenViejo).statusCode())
                .as("como USUARIO no ve un ticket ajeno").isEqualTo(404);

        assertThat(patch("/api/v1/usuarios/" + carlaId, "{\"rol\":\"TECNICO\"}", admin.token())
                .statusCode()).isEqualTo(200);

        assertThat(get(TICKETS + "/" + ticketAjeno, tokenViejo).statusCode())
                .as("con el mismo token, ahora como TECNICO ve el ticket sin asignar").isEqualTo(200);
    }

    // ---------------------------------------------------------- utilidades

    private static String correoNuevo(String nombre) {
        return nombre + "." + UUID.randomUUID().toString().substring(0, 8) + "@unistmo.edu.mx";
    }

    private long registrar(String nombre, String correo) throws Exception {
        HttpResponse<String> respuesta = post("/api/v1/auth/registro", """
                {"nombre":"%s","correo":"%s","contrasena":"%s"}
                """.formatted(nombre, correo, CONTRASENA), null);
        assertThat(respuesta.statusCode()).as("registro de " + correo).isEqualTo(201);
        assertThat(JsonPath.<String>read(respuesta.body(), "$.rol")).isEqualTo("USUARIO");
        return numero(respuesta, "$.id");
    }

    private String login(String correo) throws Exception {
        HttpResponse<String> respuesta = post("/api/v1/auth/login", """
                {"correo":"%s","contrasena":"%s"}
                """.formatted(correo, CONTRASENA), null);
        assertThat(respuesta.statusCode()).as("login de " + correo).isEqualTo(200);
        return JsonPath.read(respuesta.body(), "$.token");
    }

    private int comentar(long ticketId, String texto, boolean interno, String token) throws Exception {
        return post(TICKETS + "/" + ticketId + "/comentarios",
                "{\"texto\":\"" + texto + "\",\"interno\":" + interno + "}", token).statusCode();
    }

    private int estado(long ticketId, String estado, String motivo, Sesion quien) throws Exception {
        return cambiarEstado(ticketId, estado, motivo, quien).statusCode();
    }

    private List<Long> idsDelListado(String filtros, String token) throws Exception {
        HttpResponse<String> respuesta = get(TICKETS + filtros, token);
        assertThat(respuesta.statusCode()).isEqualTo(200);
        return ids(respuesta, "$.contenido[*].id");
    }

    private static List<Long> ids(HttpResponse<String> respuesta, String ruta) {
        List<Number> valores = JsonPath.read(respuesta.body(), ruta);
        return valores.stream().map(Number::longValue).toList();
    }
}
