package mx.edu.tidesk.ti_desk;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Con el perfil "dev", Flyway también aplica db/seed-dev: un usuario demo por rol y los
 * datos de la demo del parcial (activos, tickets, comentarios e historial).
 * La prueba contraria (sin perfil no hay usuarios demo) está en InfraestructuraTest.
 */
@ActiveProfiles("dev")
class SemillaDesarrolloTest extends IntegracionBaseTest {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void conPerfilDevSeCargaUnUsuarioDemoPorRol() {
        List<String> roles = jdbc.queryForList(
                "SELECT rol FROM usuario WHERE email LIKE '%.demo@unistmo.edu.mx' ORDER BY rol",
                String.class);

        assertThat(roles).containsExactly("ADMIN", "TECNICO", "USUARIO");
    }

    @Test
    void laSemillaEsRepetibleYNoOcupaNumeroDeVersion() {
        List<String> semillas = jdbc.queryForList(
                "SELECT script FROM flyway_schema_history WHERE version IS NULL AND success = true "
                        + "ORDER BY installed_rank",
                String.class);

        assertThat(semillas).containsExactly("R__datos_semilla_usuarios.sql", "R__demo_tickets.sql");
    }

    @Test
    void laSemillaDemoCubreTodosLosEstadosDelTicket() {
        List<String> estados = jdbc.queryForList(
                "SELECT DISTINCT estado FROM ticket ORDER BY estado", String.class);

        assertThat(estados).containsExactly(
                "ABIERTO", "ASIGNADO", "CANCELADO", "CERRADO", "EN_ESPERA", "EN_PROCESO", "RESUELTO");
    }

    @Test
    void laSemillaDemoTraeTicketsVencidosYEnRiesgo() {
        Integer vencidos = jdbc.queryForObject(
                "SELECT count(*) FROM ticket WHERE sla_vencido AND estado NOT IN "
                        + "('RESUELTO', 'CERRADO', 'CANCELADO')", Integer.class);
        Integer enRiesgo = jdbc.queryForObject(
                "SELECT count(*) FROM ticket WHERE sla_en_riesgo", Integer.class);

        assertThat(vencidos).isPositive();
        assertThat(enRiesgo).isPositive();
    }

    @Test
    void elHistorialDeCadaTicketTerminaEnSuEstadoActual() {
        Integer inconsistentes = jdbc.queryForObject("""
                SELECT count(*) FROM ticket t
                WHERE t.estado <> (SELECT h.estado_nuevo FROM historial_estado h
                                   WHERE h.ticket_id = t.id
                                   ORDER BY h.fecha DESC, h.id DESC LIMIT 1)
                """, Integer.class);

        assertThat(inconsistentes).isZero();
    }

    @Test
    void elFolioDeLaDemoSigueElConsecutivo() {
        Integer tickets = jdbc.queryForObject("SELECT count(*) FROM ticket", Integer.class);
        Integer ultimo = jdbc.queryForObject("SELECT sum(ultimo)::int FROM folio_secuencia", Integer.class);

        assertThat(ultimo).isEqualTo(tickets);
    }
}
