package mx.edu.tidesk.ti_desk.activo;

import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import mx.edu.tidesk.ti_desk.IntegracionBaseTest;
import mx.edu.tidesk.ti_desk.seguridad.WithMockCustomUser;
import mx.edu.tidesk.ti_desk.ticket.Categoria;
import mx.edu.tidesk.ti_desk.ticket.EstadoTicket;
import mx.edu.tidesk.ti_desk.ticket.Prioridad;
import mx.edu.tidesk.ti_desk.ticket.Ticket;
import mx.edu.tidesk.ti_desk.ticket.TicketRepository;
import mx.edu.tidesk.ti_desk.usuario.Rol;
import mx.edu.tidesk.ti_desk.usuario.Usuario;
import mx.edu.tidesk.ti_desk.usuario.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas de integración del inventario (RF-13 y RF-14).
 */
@AutoConfigureMockMvc
class ActivoControllerTest extends IntegracionBaseTest {

    private static final String RUTA = "/api/v1/activos";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TicketRepository ticketRepository;

    @Autowired
    private ActivoRepository activoRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    private static String activo(String etiqueta, String tipo) {
        return """
                {"etiquetaInventario":"%s","tipo":"%s","marca":"Dell",
                 "modelo":"Latitude 5420","numeroSerie":"SN-123","ubicacion":"Edificio A"}
                """.formatted(etiqueta, tipo);
    }

    @Test
    @WithMockCustomUser(rol = Rol.ADMIN)
    void adminDaDeAltaUnActivoYRecibe201ConLocation() throws Exception {
        mockMvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON)
                        .content(activo("TID-LAP-901", "LAPTOP")))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.etiquetaInventario").value("TID-LAP-901"))
                .andExpect(jsonPath("$.estado").value("ACTIVO"));
    }

    @Test
    @WithMockCustomUser(rol = Rol.ADMIN)
    void adminDaDeAltaUnServidor() throws Exception {
        mockMvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON)
                        .content(activo("TID-SRV-901", "SERVIDOR")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("SERVIDOR"));
    }

    @Test
    @WithMockCustomUser(rol = Rol.TECNICO)
    void tecnicoNoPuedeDarDeAltaResponde403() throws Exception {
        mockMvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON)
                        .content(activo("TID-LAP-902", "LAPTOP")))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    @WithMockCustomUser(rol = Rol.USUARIO)
    void usuarioNoPuedeDarDeAltaResponde403() throws Exception {
        mockMvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON)
                        .content(activo("TID-LAP-903", "LAPTOP")))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockCustomUser(rol = Rol.TECNICO)
    void tecnicoPuedeConsultarLaLista() throws Exception {
        mockMvc.perform(get(RUTA))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockCustomUser(rol = Rol.USUARIO)
    void usuarioNoPuedeConsultarElInventarioResponde403() throws Exception {
        mockMvc.perform(get(RUTA))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockCustomUser(rol = Rol.ADMIN)
    void etiquetaDeMasDe40CaracteresResponde400() throws Exception {
        mockMvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON)
                        .content(activo("A".repeat(41), "LAPTOP")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.etiquetaInventario").exists());
    }

    @Test
    @WithMockCustomUser(rol = Rol.ADMIN)
    void activoInexistenteResponde404ConProblemJson() throws Exception {
        mockMvc.perform(get(RUTA + "/999999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void sinTokenResponde401() throws Exception {
        mockMvc.perform(get(RUTA))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockCustomUser(rol = Rol.ADMIN)
    void adminActualizaUnActivoYRecibe200() throws Exception {
        String json = """
            {"etiquetaInventario":"TID-LAP-999","tipo":"LAPTOP","marca":"Dell"}
            """;
        var creado = mockMvc.perform(post(RUTA)
                .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andReturn();
        long id = ((Number) JsonPath.read(creado.getResponse().getContentAsString(), "$.id")).longValue();

        String jsonActualizado = """
            {"etiquetaInventario":"TID-LAP-999","tipo":"ESCRITORIO","marca":"HP"}
            """;
        mockMvc.perform(put(RUTA + "/" + id)
                .contentType(MediaType.APPLICATION_JSON).content(jsonActualizado))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("ESCRITORIO"))
                .andExpect(jsonPath("$.marca").value("HP"));
    }

    @Test
    @WithMockCustomUser(rol = Rol.ADMIN)
    void actualizarActivoInexistenteResponde404() throws Exception {
        String json = """
            {"etiquetaInventario":"TID-LAP-000","tipo":"LAPTOP"}
            """;
        mockMvc.perform(put(RUTA + "/9999")
                .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockCustomUser(rol = Rol.TECNICO)
    void tecnicoNoPuedeActualizarResponde403() throws Exception {
        String json = """
            {"etiquetaInventario":"TID-LAP-001","tipo":"LAPTOP"}
            """;
        mockMvc.perform(put(RUTA + "/1")
                .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockCustomUser(rol = Rol.ADMIN)
    void historialDeTicketsDeActivoExistenteDevuelve200() throws Exception {
        // 1. Crear un activo real
        var creadoActivo = mockMvc.perform(post(RUTA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(activo("TID-HIS-001", "LAPTOP")))
                .andExpect(status().isCreated())
                .andReturn();
        long activoId = ((Number) JsonPath.read(
                creadoActivo.getResponse().getContentAsString(), "$.id")).longValue();

        // 2. Crear un usuario de prueba si no existe
        Usuario solicitante = new Usuario();
        solicitante.setNombre("Solicitante Prueba");
        solicitante.setEmail("solicitante.prueba@tidesk.mx");
        solicitante.setPasswordHash("hash");
        solicitante.setRol(Rol.USUARIO);
        solicitante.setActivo(true);
        solicitante = usuarioRepository.save(solicitante);

        // 3. Crear un ticket directo en BD
        Activo activo = activoRepository.findById(activoId).orElseThrow();
        Ticket ticket = new Ticket();
        ticket.setFolio("TID-2026-00001");
        ticket.setTitulo("Falla de red");
        ticket.setDescripcion("Sin conexion en aula");
        ticket.setCategoria(Categoria.RED);
        ticket.setPrioridad(Prioridad.ALTA);
        ticket.setEstado(EstadoTicket.ABIERTO);
        ticket.setSolicitante(solicitante);
        ticket.setActivo(activo);
        ticket.setCreadoEn(Instant.now());
        ticket.setFechaLimiteSla(Instant.now().plusSeconds(3600));
        ticketRepository.save(ticket);

        // 4. Consultar el historial -> 200 y 1 ticket
        mockMvc.perform(get(RUTA + "/" + activoId + "/tickets"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].activoId").value(activoId));
    }

    @Test
    @WithMockCustomUser(rol = Rol.ADMIN)
    void historialDeTicketsDeActivoInexistenteDevuelve404() throws Exception {
        mockMvc.perform(get(RUTA + "/999999/tickets"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    @WithMockCustomUser(rol = Rol.USUARIO)
    void historialDeTicketsDeActivoComoUsuarioDevuelve403() throws Exception {
        mockMvc.perform(get(RUTA + "/1/tickets"))
                .andExpect(status().isForbidden());
    }
}