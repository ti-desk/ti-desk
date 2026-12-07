package mx.edu.tidesk.ti_desk.notificacion;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import com.jayway.jsonpath.JsonPath;

import mx.edu.tidesk.ti_desk.ApiIntegracionTest;
import mx.edu.tidesk.ti_desk.sla.CalculadoraSla;
import mx.edu.tidesk.ti_desk.sla.PoliticaSlaRepository;
import mx.edu.tidesk.ti_desk.sla.RevisorSlaJob;
import mx.edu.tidesk.ti_desk.ticket.TicketRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;

/**
 * RF-12 de punta a punta con un Mailpit real (el mismo que usa docker-compose): se hace el
 * trabajo por la API (asignar, cambiar de estado, reasignar), se deja vencer el SLA con un
 * reloj fijo y se lee de Mailpit quién recibió cada correo y qué decía.
 *
 * <p>Los correos salen en el mismo hilo de la petición, después del commit, así que cuando la
 * respuesta HTTP regresa el mensaje ya llegó a Mailpit. Aun así se espera un momento a que
 * aparezca. Cada prueba crea sus propios usuarios con correos únicos y solo mira los
 * mensajes de esos correos, así que no importa lo que dejen las demás pruebas.
 */
@TestPropertySource(properties = "tidesk.correo.activo=true")
class NotificacionMailpitIntegracionTest extends ApiIntegracionTest {

    private static final GenericContainer<?> MAILPIT = new GenericContainer<>("axllent/mailpit")
            .withExposedPorts(1025, 8025)
            .waitingFor(Wait.forHttp("/api/v1/info").forPort(8025));

    static {
        MAILPIT.start();
    }

    @DynamicPropertySource
    static void servidorDeCorreo(DynamicPropertyRegistry registro) {
        registro.add("spring.mail.host", MAILPIT::getHost);
        registro.add("spring.mail.port", () -> MAILPIT.getMappedPort(1025));
    }

    @Autowired
    private TicketRepository tickets;

    @Autowired
    private PoliticaSlaRepository politicas;

    @Autowired
    private ApplicationEventPublisher eventos;

    private final HttpClient clienteMailpit = HttpClient.newHttpClient();

    /** Un mensaje leído de Mailpit. */
    private record CorreoRecibido(String asunto, String cuerpo) {
    }

    // ------------------------------------------------------------ asignación

    @Test
    void alAsignarElTecnicoRecibeElAvisoYElSolicitanteElCambioDeEstado() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        Sesion tecnico = nuevaSesion("TECNICO");
        Sesion solicitante = nuevaSesion("USUARIO");
        long id = nuevoTicket(solicitante);
        String folio = folioDe(id);

        assertThat(asignar(id, tecnico.id(), admin).statusCode()).isEqualTo(200);

        CorreoRecibido alTecnico = unico(esperarCorreos(correoDe(tecnico), 1));
        assertThat(alTecnico.asunto()).isEqualTo("[TI-Desk] Te asignaron el ticket " + folio);
        assertThat(alTecnico.cuerpo())
                .contains("Hola Prueba QA")
                .contains("Te asignaron el ticket " + folio)
                .contains("Prioridad: Alta")
                .containsPattern("Fecha límite de resolución: \\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}");

        CorreoRecibido alSolicitante = unico(esperarCorreos(correoDe(solicitante), 1));
        assertThat(alSolicitante.asunto()).isEqualTo("[TI-Desk] " + folio + ": ahora está Asignado");
        assertThat(alSolicitante.cuerpo())
                .contains("Estado anterior: Abierto")
                .contains("Estado nuevo: Asignado")
                .contains("Técnico asignado: Prueba QA");

        assertThat(correosPara(correoDe(admin)))
                .as("quien asignó no recibe correo de su propia acción").isEmpty();
    }

    @Test
    void siElTecnicoSeAutoasignaSoloSeAvisaAlSolicitante() throws Exception {
        Sesion tecnico = nuevaSesion("TECNICO");
        Sesion solicitante = nuevaSesion("USUARIO");
        long id = nuevoTicket(solicitante);

        assertThat(asignar(id, null, tecnico).statusCode()).isEqualTo(200);

        esperarCorreos(correoDe(solicitante), 1);
        assertThat(correosPara(correoDe(tecnico)))
                .as("el técnico que se autoasigna no recibe correo").isEmpty();
    }

    @Test
    void alReasignarSoloElNuevoTecnicoRecibeElAvisoDeReasignacion() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        Sesion primero = nuevaSesion("TECNICO");
        Sesion segundo = nuevaSesion("TECNICO");
        Sesion solicitante = nuevaSesion("USUARIO");
        long id = nuevoTicket(solicitante);
        String folio = folioDe(id);
        assertThat(asignar(id, primero.id(), admin).statusCode()).isEqualTo(200);

        assertThat(asignar(id, segundo.id(), admin).statusCode()).isEqualTo(200);

        CorreoRecibido alNuevo = unico(esperarCorreos(correoDe(segundo), 1));
        assertThat(alNuevo.asunto()).isEqualTo("[TI-Desk] Te reasignaron el ticket " + folio);
        assertThat(alNuevo.cuerpo()).contains("Motivo: Reasignado a otro técnico");
        assertThat(esperarCorreos(correoDe(primero), 1))
                .as("el técnico anterior solo tiene el aviso de la primera asignación")
                .allSatisfy(correo -> assertThat(correo.asunto()).contains("Te asignaron"));
        assertThat(esperarCorreos(correoDe(solicitante), 1))
                .as("reasignar no cambia el estado, así que el solicitante no recibe otro correo")
                .hasSize(1);
    }

    // ---------------------------------------------------- cambio de estado

    @Test
    void alCambiarDeEstadoElSolicitanteRecibeEstadosMotivoYTecnico() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        Sesion tecnico = nuevaSesion("TECNICO");
        Sesion solicitante = nuevaSesion("USUARIO");
        long id = nuevoTicket(solicitante);
        String folio = folioDe(id);
        assertThat(asignar(id, tecnico.id(), admin).statusCode()).isEqualTo(200);

        assertThat(cambiarEstado(id, "EN_PROCESO", "Ya estoy revisando el equipo", tecnico)
                .statusCode()).isEqualTo(200);

        List<CorreoRecibido> correos = esperarCorreos(correoDe(solicitante), 2);
        CorreoRecibido cambio = unico(conAsunto(correos, "ahora está En proceso"));
        assertThat(cambio.asunto()).isEqualTo("[TI-Desk] " + folio + ": ahora está En proceso");
        assertThat(cambio.cuerpo())
                .contains("Hola Prueba QA")
                .contains("Estado anterior: Asignado")
                .contains("Estado nuevo: En proceso")
                .contains("Motivo: Ya estoy revisando el equipo")
                .contains("Técnico asignado: Prueba QA")
                .containsPattern("Fecha del cambio: \\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}")
                .contains("no respondas a este correo");
        assertThat(correosPara(correoDe(tecnico)))
                .as("el técnico solo tiene el aviso de asignación, no el de su propio cambio")
                .hasSize(1);
    }

    @Test
    void siElSolicitanteCancelaSuTicketNoRecibeCorreoDeSuPropiaAccion() throws Exception {
        Sesion solicitante = nuevaSesion("USUARIO");
        long id = nuevoTicket(solicitante);

        assertThat(cambiarEstado(id, "CANCELADO", "Ya se resolvió solo", solicitante)
                .statusCode()).isEqualTo(200);

        assertThat(correosPara(correoDe(solicitante))).isEmpty();
    }

    // ------------------------------------------------------------ SLA vencido

    @Test
    void alVencerElSlaElTecnicoRecibeElAvisoConLosDatosDelTicket() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        Sesion tecnico = nuevaSesion("TECNICO");
        Sesion solicitante = nuevaSesion("USUARIO");
        long id = nuevoTicket(solicitante);
        String folio = folioDe(id);
        assertThat(asignar(id, tecnico.id(), admin).statusCode()).isEqualTo(200);

        // Prioridad ALTA = 24 h. Con el reloj 25 h adelante el ticket ya venció.
        Instant ahora = Instant.now().plus(Duration.ofHours(25));
        RevisorSlaJob revisor = new RevisorSlaJob(tickets,
                new CalculadoraSla(Clock.fixed(ahora, ZoneOffset.UTC), politicas), eventos);
        revisor.revisarTickets();

        List<CorreoRecibido> correos = esperarCorreos(correoDe(tecnico), 2);
        CorreoRecibido vencido = unico(conAsunto(correos, "SLA vencido"));
        assertThat(vencido.asunto()).isEqualTo("[TI-Desk] SLA vencido: " + folio);
        assertThat(vencido.cuerpo())
                .contains("Hola Prueba QA")
                .contains("El ticket " + folio)
                .contains("ya venció su SLA")
                .contains("Prioridad: Alta")
                .containsPattern("Fecha límite que se pasó: \\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}")
                .contains("Solicitante: Prueba QA");

        revisor.revisarTickets();
        assertThat(correosPara(correoDe(tecnico)))
                .as("una segunda revisión no repite el aviso: el ticket ya está vencido")
                .hasSize(2);
    }

    // -------------------------------------------------------------- utilidades

    private String correoDe(Sesion sesion) {
        return jdbc.queryForObject("SELECT email FROM usuario WHERE id = ?", String.class, sesion.id());
    }

    private String folioDe(long ticketId) {
        return jdbc.queryForObject("SELECT folio FROM ticket WHERE id = ?", String.class, ticketId);
    }

    private static CorreoRecibido unico(List<CorreoRecibido> correos) {
        assertThat(correos).hasSize(1);
        return correos.get(0);
    }

    private static List<CorreoRecibido> conAsunto(List<CorreoRecibido> correos, String fragmento) {
        return correos.stream().filter(correo -> correo.asunto().contains(fragmento)).toList();
    }

    /** Espera (hasta 5 s) a que lleguen al menos {@code minimo} correos para esa dirección. */
    private List<CorreoRecibido> esperarCorreos(String direccion, int minimo) throws Exception {
        List<CorreoRecibido> correos = correosPara(direccion);
        for (int intento = 0; intento < 50 && correos.size() < minimo; intento++) {
            Thread.sleep(100);
            correos = correosPara(direccion);
        }
        assertThat(correos).as("correos recibidos por " + direccion).hasSizeGreaterThanOrEqualTo(minimo);
        return correos;
    }

    /** Todos los correos que Mailpit tiene para esa dirección, con su texto completo. */
    private List<CorreoRecibido> correosPara(String direccion) throws Exception {
        String lista = mailpit("/api/v1/messages?limit=500");
        List<String> ids = JsonPath.read(lista, "$.messages[*].ID");
        List<String> destinos = JsonPath.read(lista, "$.messages[*].To[0].Address");
        List<String> asuntos = JsonPath.read(lista, "$.messages[*].Subject");
        List<CorreoRecibido> propios = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++) {
            if (direccion.equalsIgnoreCase(destinos.get(i))) {
                String detalle = mailpit("/api/v1/message/" + ids.get(i));
                propios.add(new CorreoRecibido(asuntos.get(i), JsonPath.read(detalle, "$.Text")));
            }
        }
        return propios;
    }

    private String mailpit(String ruta) throws Exception {
        URI uri = URI.create("http://" + MAILPIT.getHost() + ":" + MAILPIT.getMappedPort(8025) + ruta);
        HttpResponse<String> respuesta = clienteMailpit.send(
                HttpRequest.newBuilder(uri).GET().build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertThat(respuesta.statusCode()).as("Mailpit " + ruta).isEqualTo(200);
        return respuesta.body();
    }
}
