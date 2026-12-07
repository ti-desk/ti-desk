package mx.edu.tidesk.ti_desk.seguridad;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import mx.edu.tidesk.ti_desk.ApiIntegracionTest;

/**
 * Verificación del 100 % de los endpoints protegidos para el Release v0.5.0
 * (CP-041, CP-042 y CP-043 del plan de pruebas; ADR-003).
 *
 * <p>La lista {@link #PROTEGIDOS} es el inventario de la API. La prueba
 * {@link #elInventarioCubreTodosLosEndpointsDeLaAplicacion()} la compara con los
 * endpoints que Spring registra al arrancar: si alguien agrega un endpoint nuevo (por
 * ejemplo, la edición o la baja de activos de RF-13) y no lo agrega aquí, el build falla. Así el
 * "100 % protegido" se mantiene solo y no depende de revisar a mano.
 */
class ProteccionEndpointsIntegracionTest extends ApiIntegracionTest {

    /** Endpoints que no piden token (ADR-003, punto 6). */
    private static final Set<String> PUBLICOS = Set.of(
            "POST /api/v1/auth/registro",
            "POST /api/v1/auth/login");

    /** Todos los endpoints de negocio, que piden token. {id} se prueba con 1. */
    private static final List<String> PROTEGIDOS = List.of(
            "GET /api/v1/usuarios/me",
            "GET /api/v1/usuarios",
            "PATCH /api/v1/usuarios/{id}",
            "POST /api/v1/tickets",
            "GET /api/v1/tickets",
            "GET /api/v1/tickets/{id}",
            "PATCH /api/v1/tickets/{id}/estado",
            "PATCH /api/v1/tickets/{id}/asignacion",
            "PATCH /api/v1/tickets/{id}/prioridad",
            "POST /api/v1/tickets/{ticketId}/comentarios",
            "GET /api/v1/tickets/{ticketId}/comentarios",
            "GET /api/v1/activos",
            "GET /api/v1/activos/{id}",
            "POST /api/v1/activos",
            "GET /api/v1/activos/{id}/tickets", 
            "DELETE /api/v1/activos/{id}",
            "PUT /api/v1/activos/{id}"); // <-- NUEVA LÍNEA

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mapeos;

    // --------------------------------------------- Inventario de la API

    @Test
    void elInventarioCubreTodosLosEndpointsDeLaAplicacion() {
        Set<String> registrados = new TreeSet<>();
        mapeos.getHandlerMethods().forEach((info, metodo) -> {
            String paquete = metodo.getBeanType().getPackageName();
            if (!paquete.startsWith("mx.edu.tidesk")) {
                return; // /error de Spring y la documentación de springdoc
            }
            for (String ruta : info.getPatternValues()) {
                info.getMethodsCondition().getMethods()
                        .forEach(m -> registrados.add(m.name() + " " + ruta));
            }
        });

        Set<String> inventario = new TreeSet<>(PROTEGIDOS);
        inventario.addAll(PUBLICOS);
        assertThat(registrados)
                .as("Endpoint nuevo: agrégalo a PROTEGIDOS o a PUBLICOS y a sus casos de rol")
                .isEqualTo(inventario);
    }

    // ---------------------------------------------- CP-041 Sin token: 401

    @ParameterizedTest(name = "{0}")
    @MethodSource("protegidos")
    void cp041CadaEndpointProtegidoSinTokenResponde401ConProblemJson(String endpoint) throws Exception {
        HttpResponse<String> respuesta = enviar(endpoint, null);

        assertThat(respuesta.statusCode()).isEqualTo(401);
        assertThat(tipoDeContenido(respuesta)).startsWith(PROBLEM_JSON);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("protegidos")
    void cp041CadaEndpointProtegidoConTokenInventadoResponde401(String endpoint) throws Exception {
        HttpResponse<String> respuesta = enviar(endpoint, "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.firma-falsa");

        assertThat(respuesta.statusCode()).isEqualTo(401);
        assertThat(tipoDeContenido(respuesta)).startsWith(PROBLEM_JSON);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("publicos")
    void cp041LosEndpointsPublicosNoPidenToken(String endpoint) throws Exception {
        HttpResponse<String> respuesta = enviar(endpoint, null);

        assertThat(respuesta.statusCode()).as("con cuerpo vacío falla la validación, no la seguridad")
                .isEqualTo(400);
    }

    @Test
    void cp041ActuatorSoloExponeHealthSinToken() throws Exception {
        assertThat(get("/actuator/health", null).statusCode()).isEqualTo(200);
        assertThat(get("/actuator/info", null).statusCode()).isEqualTo(401);
        assertThat(get("/actuator/env", null).statusCode()).isEqualTo(401);
        assertThat(get("/actuator/beans", null).statusCode()).isEqualTo(401);
    }

    // ------------------------------------- CP-042 Rol sin permiso: 403

    static Stream<Arguments> rolSinPermiso() {
        return Stream.of(
                Arguments.of("USUARIO", "GET /api/v1/usuarios"),
                Arguments.of("TECNICO", "GET /api/v1/usuarios"),
                Arguments.of("USUARIO", "PATCH /api/v1/usuarios/{id}"),
                Arguments.of("TECNICO", "PATCH /api/v1/usuarios/{id}"),
                Arguments.of("USUARIO", "PATCH /api/v1/tickets/{id}/prioridad"),
                Arguments.of("TECNICO", "PATCH /api/v1/tickets/{id}/prioridad"),
                Arguments.of("USUARIO", "PATCH /api/v1/tickets/{id}/asignacion"),
                Arguments.of("USUARIO", "GET /api/v1/activos"),
                Arguments.of("USUARIO", "GET /api/v1/activos/{id}"),
                Arguments.of("USUARIO", "POST /api/v1/activos"),
                Arguments.of("TECNICO", "POST /api/v1/activos"),
                Arguments.of("USUARIO", "GET /api/v1/activos/{id}/tickets"),
                Arguments.of("USUARIO", "PUT /api/v1/activos/{id}"),   // <-- NUEVA
                Arguments.of("TECNICO", "PUT /api/v1/activos/{id}"));  // <-- NUEVA
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("rolSinPermiso")
    void cp042UnRolSinPermisoRecibe403ConProblemJson(String rol, String endpoint) throws Exception {
        Sesion solicitante = nuevaSesion("USUARIO");
        Sesion quien = "USUARIO".equals(rol) ? solicitante : nuevaSesion(rol);
        long ticket = nuevoTicket(solicitante);

        HttpResponse<String> respuesta = enviar(endpoint, quien.token(), ticket, quien.id(), activoNuevo());

        assertThat(respuesta.statusCode()).isEqualTo(403);
        assertThat(tipoDeContenido(respuesta)).startsWith(PROBLEM_JSON);
    }

    // ----------------------------- CP-042 Rol correcto: acceso permitido

    static Stream<Arguments> rolConPermiso() {
        return Stream.of(
                Arguments.of("USUARIO", "GET /api/v1/usuarios/me", 200),
                Arguments.of("ADMIN", "GET /api/v1/usuarios", 200),
                Arguments.of("ADMIN", "PATCH /api/v1/usuarios/{id}", 200),
                Arguments.of("USUARIO", "POST /api/v1/tickets", 201),
                Arguments.of("USUARIO", "GET /api/v1/tickets", 200),
                Arguments.of("USUARIO", "GET /api/v1/tickets/{id}", 200),
                Arguments.of("USUARIO", "PATCH /api/v1/tickets/{id}/estado", 200),
                Arguments.of("TECNICO", "PATCH /api/v1/tickets/{id}/asignacion", 200),
                Arguments.of("ADMIN", "PATCH /api/v1/tickets/{id}/prioridad", 200),
                Arguments.of("USUARIO", "POST /api/v1/tickets/{ticketId}/comentarios", 201),
                Arguments.of("USUARIO", "GET /api/v1/tickets/{ticketId}/comentarios", 200),
                Arguments.of("TECNICO", "GET /api/v1/activos", 200),
                Arguments.of("TECNICO", "GET /api/v1/activos/{id}", 200),
                Arguments.of("ADMIN", "POST /api/v1/activos", 201),
                Arguments.of("TECNICO", "GET /api/v1/activos/{id}/tickets", 200),
                Arguments.of("ADMIN", "DELETE /api/v1/activos/{id}", 204),
                 Arguments.of("ADMIN", "PUT /api/v1/activos/{id}", 200)); // <-- NUEVA
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("rolConPermiso")
    void cp042ElRolCorrectoPuedeUsarElEndpoint(String rol, String endpoint, int esperado) throws Exception {
        Sesion solicitante = nuevaSesion("USUARIO");
        Sesion quien = "USUARIO".equals(rol) ? solicitante : nuevaSesion(rol);
        long ticket = nuevoTicket(solicitante);
        long objetivo = endpoint.startsWith("PATCH /api/v1/usuarios") ? nuevaSesion("USUARIO").id() : quien.id();

        HttpResponse<String> respuesta = enviar(endpoint, quien.token(), ticket, objetivo, activoNuevo());

        assertThat(respuesta.statusCode()).as(respuesta.body()).isEqualTo(esperado);
    }

    @Test
    void cadaEndpointProtegidoTieneCasoPositivoYNegativo() {
        Set<String> positivos = new TreeSet<>();
        rolConPermiso().forEach(a -> positivos.add((String) a.get()[1]));
        assertThat(positivos).as("caso de acceso permitido").containsExactlyInAnyOrderElementsOf(PROTEGIDOS);
        // El caso negativo de todos es CP-041 (sin token); los de solo ADMIN o TECNICO
        // además tienen su 403 en rolSinPermiso().
    }

    // ---------------------------------------------------------- utilidades

    static Stream<String> protegidos() {
        return PROTEGIDOS.stream();
    }

    static Stream<String> publicos() {
        return PUBLICOS.stream();
    }

    private HttpResponse<String> enviar(String endpoint, String token) throws Exception {
        return enviar(endpoint, token, 1, 1, 1);
    }

    /** Un activo dado de alta por un ADMIN, para los casos de GET /activos/{id}. */
    private long activoNuevo() throws Exception {
        HttpResponse<String> respuesta = post("/api/v1/activos", cuerpoPara("/api/v1/activos"),
                nuevaSesion("ADMIN").token());
        assertThat(respuesta.statusCode()).isEqualTo(201);
        return numero(respuesta, "$.id");
    }

    /** Hace la petición con un cuerpo válido para cada endpoint. */
    private HttpResponse<String> enviar(String endpoint, String token, long ticketId, long usuarioId,
            long activoId) throws Exception {
        String[] partes = endpoint.split(" ");
        String metodo = partes[0];
        String ruta = partes[1]
                .replace("{ticketId}", String.valueOf(ticketId))
                .replace("/usuarios/{id}", "/usuarios/" + usuarioId)
                .replace("/activos/{id}", "/activos/" + activoId)
                .replace("{id}", String.valueOf(ticketId));
        String cuerpo = cuerpoPara(partes[1]);
        return switch (metodo) {
            case "GET" -> get(ruta, token);
            case "POST" -> post(ruta, cuerpo, token);
            case "PATCH" -> patch(ruta, cuerpo, token);
            case "DELETE" -> delete(ruta, token);
            case "PUT" -> put(ruta, cuerpo, token);
            default -> throw new IllegalArgumentException(metodo);
        };
    }

    private static String cuerpoPara(String ruta) {
        if (ruta.endsWith("/auth/registro") || ruta.endsWith("/auth/login")) {
            return "{}";
        }
        
        if (ruta.endsWith("/activos/{id}")) {
            return "{\"etiquetaInventario\":\"TID-PRB-" + UUID.randomUUID().toString().substring(0, 8)
                    + "\",\"tipo\":\"LAPTOP\"}";
        }
        if (ruta.endsWith("/usuarios/{id}")) {
            return "{\"rol\":\"TECNICO\"}";
        }
        if (ruta.endsWith("/estado")) {
            return "{\"estado\":\"CANCELADO\",\"motivo\":\"Ya no hace falta\"}";
        }
        if (ruta.endsWith("/asignacion")) {
            return "{}";
        }
        if (ruta.endsWith("/prioridad")) {
            return "{\"prioridad\":\"CRITICA\"}";
        }
        if (ruta.endsWith("/activos")) {
            // La etiqueta es única: una distinta en cada petición.
            return "{\"etiquetaInventario\":\"TID-PRB-" + UUID.randomUUID().toString().substring(0, 8)
                    + "\",\"tipo\":\"LAPTOP\"}";
        }
        if (ruta.endsWith("/comentarios")) {
            return "{\"texto\":\"¿Hay novedades?\"}";
        }
        return """
                {"titulo":"Sin acceso al correo","descripcion":"No abre Outlook",
                 "categoria":"CORREO","prioridad":"BAJA"}
                """;
    }
}
