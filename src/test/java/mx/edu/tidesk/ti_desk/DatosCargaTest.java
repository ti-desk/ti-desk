package mx.edu.tidesk.ti_desk;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Sprint 5 (TID-56): con los perfiles "dev" y "carga", Flyway también aplica db/seed-carga,
 * con 25 usuarios de carga y 10 000 tickets para la prueba con k6.
 * Revisa que los datos respeten las mismas reglas que la aplicación.
 */
@ActiveProfiles({"dev", "carga"})
class DatosCargaTest extends IntegracionBaseTest {

    private static final int TICKETS_DEMO = 19;
    private static final int TICKETS_CARGA = 10_000;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    Environment entorno;

    @Test
    void elPerfilCargaApagaElLogDeSql() {
        assertThat(entorno.getProperty("spring.jpa.show-sql", Boolean.class)).isFalse();
        assertThat(entorno.getProperty("spring.jpa.properties.hibernate.format_sql", Boolean.class))
                .isFalse();
    }

    @Test
    void seCarganLosDiezMilTicketsYLosUsuariosDeCarga() {
        Integer tickets = jdbc.queryForObject("SELECT count(*) FROM ticket", Integer.class);
        Integer usuarios = jdbc.queryForObject(
                "SELECT count(*) FROM usuario WHERE rol = 'USUARIO' AND email LIKE 'carga.usuario%'",
                Integer.class);
        Integer tecnicos = jdbc.queryForObject(
                "SELECT count(*) FROM usuario WHERE rol = 'TECNICO' AND email LIKE 'carga.tecnico%'",
                Integer.class);

        assertThat(tickets).isEqualTo(TICKETS_DEMO + TICKETS_CARGA);
        assertThat(usuarios).isEqualTo(20);
        assertThat(tecnicos).isEqualTo(5);
    }

    @Test
    void laCargaSeAplicaDespuesDeLaSemillaDemo() {
        List<String> semillas = jdbc.queryForList(
                "SELECT script FROM flyway_schema_history WHERE version IS NULL AND success = true "
                        + "ORDER BY installed_rank",
                String.class);

        assertThat(semillas).containsExactly(
                "R__datos_semilla_usuarios.sql", "R__demo_tickets.sql", "R__prueba_carga_tickets.sql");
    }

    @Test
    void losFoliosSonUnicosYSiguenElConsecutivo() {
        Integer folios = jdbc.queryForObject("SELECT count(DISTINCT folio) FROM ticket", Integer.class);
        Integer ultimo = jdbc.queryForObject("SELECT sum(ultimo)::int FROM folio_secuencia", Integer.class);

        assertThat(folios).isEqualTo(TICKETS_DEMO + TICKETS_CARGA);
        assertThat(ultimo).isEqualTo(TICKETS_DEMO + TICKETS_CARGA);
    }

    @Test
    void laFechaLimiteSaleDeLaPoliticaSla() {
        Integer distintas = jdbc.queryForObject("""
                SELECT count(*) FROM ticket t JOIN politica_sla p ON p.prioridad = t.prioridad
                WHERE t.fecha_limite_sla <> t.creado_en + p.horas_resolucion * INTERVAL '1 hour'
                """, Integer.class);

        assertThat(distintas).isZero();
    }

    @Test
    void lasFechasDeCadaTicketVanEnOrdenYNoEstanEnElFuturo() {
        Integer desordenados = jdbc.queryForObject("""
                SELECT count(*) FROM ticket
                WHERE asignado_en < creado_en
                   OR primera_respuesta_en < asignado_en
                   OR resuelto_en < primera_respuesta_en
                   OR cerrado_en < resuelto_en
                   OR GREATEST(creado_en, asignado_en, primera_respuesta_en, resuelto_en, cerrado_en) > now()
                """, Integer.class);

        assertThat(desordenados).isZero();
    }

    @Test
    void elHistorialDeCadaTicketDeCargaTerminaEnSuEstadoActual() {
        Integer inconsistentes = jdbc.queryForObject("""
                SELECT count(*) FROM ticket t
                WHERE t.titulo LIKE 'Ticket de carga %'
                  AND t.estado <> (SELECT h.estado_nuevo FROM historial_estado h
                                   WHERE h.ticket_id = t.id
                                   ORDER BY h.fecha DESC, h.id DESC LIMIT 1)
                """, Integer.class);

        assertThat(inconsistentes).isZero();
    }

    @Test
    void ningunResueltoDeCargaLlevaCincoDiasParaNoDispararElCierreAutomatico() {
        Integer viejos = jdbc.queryForObject("""
                SELECT count(*) FROM ticket
                WHERE titulo LIKE 'Ticket de carga %' AND estado = 'RESUELTO'
                  AND resuelto_en <= now() - INTERVAL '5 days'
                """, Integer.class);

        assertThat(viejos).isZero();
    }

    @Test
    void ningunTicketDeCargaApuntaAUnActivoDadoDeBaja() {
        Integer deBaja = jdbc.queryForObject("""
                SELECT count(*) FROM ticket t JOIN activo a ON a.id = t.activo_id
                WHERE t.titulo LIKE 'Ticket de carga %' AND a.estado = 'BAJA'
                """, Integer.class);

        assertThat(deBaja).isZero();
    }

    @Test
    void hayTicketsAbiertosVencidosYEnRiesgoParaLaPrueba() {
        Integer vencidos = jdbc.queryForObject(
                "SELECT count(*) FROM ticket WHERE sla_vencido AND estado NOT IN "
                        + "('RESUELTO', 'CERRADO', 'CANCELADO')", Integer.class);
        Integer enRiesgo = jdbc.queryForObject(
                "SELECT count(*) FROM ticket WHERE sla_en_riesgo", Integer.class);

        assertThat(vencidos).isGreaterThan(1000);
        assertThat(enRiesgo).isGreaterThan(100);
    }
}
