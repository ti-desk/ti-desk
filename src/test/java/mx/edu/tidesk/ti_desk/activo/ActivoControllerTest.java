package mx.edu.tidesk.ti_desk.activo;

import mx.edu.tidesk.ti_desk.IntegracionBaseTest;
import mx.edu.tidesk.ti_desk.seguridad.WithMockCustomUser;
import mx.edu.tidesk.ti_desk.usuario.Rol;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas de integración del inventario (RF-13): cada endpoint con el rol
 * correcto y con uno incorrecto. @SpringBootTest y Testcontainers vienen de IntegracionBaseTest.
 */
@AutoConfigureMockMvc
class ActivoControllerTest extends IntegracionBaseTest {

    private static final String RUTA = "/api/v1/activos";

    @Autowired
    private MockMvc mockMvc;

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
        // Comprueba la migración V4 y el enum TipoActivo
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
}