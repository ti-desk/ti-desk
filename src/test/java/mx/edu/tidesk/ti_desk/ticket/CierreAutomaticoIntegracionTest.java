package mx.edu.tidesk.ti_desk.ticket;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;

import mx.edu.tidesk.ti_desk.ApiIntegracionTest;

/**
 * Pruebas de integración de RF-09 con PostgreSQL real y la API real para llevar el ticket
 * hasta RESUELTO. El job programado está apagado en las pruebas (tidesk.sla.revisor.activo=false
 * apaga @EnableScheduling), así que se arma uno con los beans reales y un {@link Clock} fijo:
 * no se espera a que pasen 5 días.
 */
class CierreAutomaticoIntegracionTest extends ApiIntegracionTest {

    private static final Duration PLAZO = Duration.ofDays(5);

    @Autowired
    private TicketRepository tickets;

    @Autowired
    private MaquinaEstadosTicket maquina;

    @Autowired
    private PlatformTransactionManager transacciones;

    @Test
    void cierraElTicketResueltoHaceCincoDiasYDejaElRenglonDelSistemaEnElHistorial() throws Exception {
        Sesion ana = nuevaSesion("USUARIO");
        Sesion tecnico = nuevaSesion("TECNICO");
        long id = ticketResuelto(ana, tecnico);
        Instant ahora = Instant.parse("2026-12-20T12:00:00Z");
        resueltoEn(id, ahora.minus(PLAZO));

        int cerrados = jobEn(ahora).cerrarVencidos();

        assertThat(cerrados).isEqualTo(1);
        assertThat(estadoEnBase(id)).isEqualTo("CERRADO");
        assertThat(jdbc.queryForObject("SELECT cerrado_en FROM ticket WHERE id = ?",
                Timestamp.class, id)).isNotNull();
        Map<String, Object> ultimo = jdbc.queryForMap(
                "SELECT estado_anterior, estado_nuevo, usuario_id, motivo FROM historial_estado "
                        + "WHERE ticket_id = ? ORDER BY id DESC LIMIT 1", id);
        assertThat(ultimo.get("estado_anterior")).isEqualTo("RESUELTO");
        assertThat(ultimo.get("estado_nuevo")).isEqualTo("CERRADO");
        assertThat(ultimo.get("usuario_id")).as("NULL = lo hizo el sistema").isNull();
        assertThat((String) ultimo.get("motivo")).startsWith("Cierre automático");
    }

    @Test
    void unSegundoAntesDelPlazoNoCierraYAlCumplirseSi() throws Exception {
        Sesion ana = nuevaSesion("USUARIO");
        Sesion tecnico = nuevaSesion("TECNICO");
        long id = ticketResuelto(ana, tecnico);
        Instant resuelto = Instant.parse("2026-12-15T09:00:00Z");
        resueltoEn(id, resuelto);

        jobEn(resuelto.plus(PLAZO).minusSeconds(1)).cerrarVencidos();
        assertThat(estadoEnBase(id)).as("4 días 23 h 59 min 59 s").isEqualTo("RESUELTO");

        jobEn(resuelto.plus(PLAZO)).cerrarVencidos();
        assertThat(estadoEnBase(id)).as("5 días exactos").isEqualTo("CERRADO");
    }

    @Test
    void noTocaTicketsQueNoEstanResueltos() throws Exception {
        Sesion ana = nuevaSesion("USUARIO");
        long abierto = nuevoTicket(ana);
        Instant ahora = Instant.now().plus(Duration.ofDays(30));

        jobEn(ahora).cerrarVencidos();

        assertThat(estadoEnBase(abierto)).isEqualTo("ABIERTO");
    }

    @Test
    void siElSolicitanteReabreElTicketYaNoSeCierraSolo() throws Exception {
        Sesion ana = nuevaSesion("USUARIO");
        Sesion tecnico = nuevaSesion("TECNICO");
        long id = ticketResuelto(ana, tecnico);
        resueltoEn(id, Instant.now().minus(Duration.ofDays(1)));

        assertThat(cambiarEstado(id, "EN_PROCESO", "Sigue fallando", ana).statusCode()).isEqualTo(200);
        Instant muchoDespues = Instant.now().plus(Duration.ofDays(30));
        jobEn(muchoDespues).cerrarVencidos();

        assertThat(estadoEnBase(id)).isEqualTo("EN_PROCESO");
        assertThat(jdbc.queryForObject("SELECT resuelto_en FROM ticket WHERE id = ?",
                Timestamp.class, id)).as("la reapertura limpia resuelto_en").isNull();
    }

    @Test
    void unaSegundaCorridaNoVuelveATocarElTicketYaCerrado() throws Exception {
        Sesion ana = nuevaSesion("USUARIO");
        Sesion tecnico = nuevaSesion("TECNICO");
        long id = ticketResuelto(ana, tecnico);
        Instant ahora = Instant.parse("2026-12-20T12:00:00Z");
        resueltoEn(id, ahora.minus(Duration.ofDays(6)));
        CierreAutomaticoJob job = jobEn(ahora);

        assertThat(job.cerrarVencidos()).isEqualTo(1);
        long version = jdbc.queryForObject("SELECT version FROM ticket WHERE id = ?", Long.class, id);
        assertThat(job.cerrarVencidos()).isZero();

        assertThat(jdbc.queryForObject("SELECT version FROM ticket WHERE id = ?", Long.class, id))
                .isEqualTo(version);
        List<String> historial = historialDe(id, ana);
        assertThat(historial).endsWith("RESUELTO", "CERRADO");
        assertThat(historial.stream().filter("CERRADO"::equals)).hasSize(1);
    }

    @Test
    void despuesDelCierreAutomaticoElTicketYaNoSePuedeReabrirNiPorElAdmin() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        Sesion ana = nuevaSesion("USUARIO");
        Sesion tecnico = nuevaSesion("TECNICO");
        long id = ticketResuelto(ana, tecnico);
        Instant ahora = Instant.parse("2026-12-20T12:00:00Z");
        resueltoEn(id, ahora.minus(Duration.ofDays(6)));
        jobEn(ahora).cerrarVencidos();

        assertThat(cambiarEstado(id, "EN_PROCESO", admin).statusCode()).isEqualTo(409);
        assertThat(estadoEnBase(id)).isEqualTo("CERRADO");
    }

    // ---------------------------------------------------------- utilidades

    private CierreAutomaticoJob jobEn(Instant ahora) {
        return new CierreAutomaticoJob(tickets, maquina, transacciones,
                Clock.fixed(ahora, ZoneOffset.UTC), PLAZO);
    }

    /** Lleva un ticket nuevo por la API hasta RESUELTO: asigna el admin y trabaja el técnico. */
    private long ticketResuelto(Sesion solicitante, Sesion tecnico) throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        long id = nuevoTicket(solicitante);
        assertThat(asignar(id, tecnico.id(), admin).statusCode()).isEqualTo(200);
        assertThat(cambiarEstado(id, "EN_PROCESO", tecnico).statusCode()).isEqualTo(200);
        assertThat(cambiarEstado(id, "RESUELTO", tecnico).statusCode()).isEqualTo(200);
        return id;
    }

    private void resueltoEn(long id, Instant fecha) {
        jdbc.update("UPDATE ticket SET resuelto_en = ? WHERE id = ?", Timestamp.from(fecha), id);
    }
}
