package mx.edu.tidesk.ti_desk.ticket.indicadores;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.http.HttpResponse;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.jayway.jsonpath.JsonPath;

import mx.edu.tidesk.ti_desk.ApiIntegracionTest;
import mx.edu.tidesk.ti_desk.comun.ParametroInvalidoException;
import mx.edu.tidesk.ti_desk.ticket.Prioridad;

/**
 * Indicadores del dashboard (RF-15) de punta a punta: los tickets se crean, se asignan, se
 * resuelven, se reabren y se cancelan con la API real, y después se leen los indicadores con
 * el servicio. A diferencia de {@code IndicadoresTicketIntegracionTest}, que inserta los
 * tickets directo en la base, aquí se comprueba que el ciclo de vida real deja los datos
 * (resuelto_en, estado, fecha límite) tal como los consultas esperan.
 *
 * <p>Cada prueba trabaja con un rango que empieza justo antes de crear sus tickets, así que
 * no importa lo que hayan dejado las demás pruebas en la base.
 */
class IndicadoresFlujoIntegracionTest extends ApiIntegracionTest {

    private static final Duration MARGEN = Duration.ofHours(1);

    @Autowired
    private IndicadoresTicketService indicadores;

    @Test
    void elResumenSigueElCicloDeVidaRealYUnaReaperturaDejaDeContarComoResuelto() throws Exception {
        Instant desde = Instant.now();
        Instant hasta = desde.plus(MARGEN);
        Sesion admin = nuevaSesion("ADMIN");
        Sesion tecnico = nuevaSesion("TECNICO");
        Sesion solicitante = nuevaSesion("USUARIO");

        long resuelto = nuevoTicket(solicitante);
        long cancelado = nuevoTicket(solicitante);
        long abierto = nuevoTicket(solicitante);
        assertThat(asignar(resuelto, tecnico.id(), admin).statusCode()).isEqualTo(200);
        assertThat(cambiarEstado(resuelto, "EN_PROCESO", tecnico).statusCode()).isEqualTo(200);
        assertThat(cambiarEstado(resuelto, "RESUELTO", "Listo", tecnico).statusCode()).isEqualTo(200);
        assertThat(cambiarEstado(cancelado, "CANCELADO", "Ya no hace falta", solicitante)
                .statusCode()).isEqualTo(200);
        assertThat(estadoEnBase(abierto)).isEqualTo("ABIERTO");

        ResumenTickets antes = indicadores.resumen(desde, hasta);

        assertThat(antes.total()).as("cuenta los 3, también el cancelado").isEqualTo(3);
        assertThat(antes.abiertos()).as("solo el que sigue abierto").isEqualTo(1);
        assertThat(antes.resueltos()).isEqualTo(1);
        assertThat(antes.vencidos()).isZero();
        assertThat(antes.tiempoPromedioResolucionHoras()).as("hay un resuelto, hay promedio").isNotNull()
                .isGreaterThanOrEqualTo(0.0);

        // El solicitante reabre el ticket resuelto: vuelve a estar abierto y ya no cuenta como resuelto.
        assertThat(cambiarEstado(resuelto, "EN_PROCESO", "Sigue fallando", solicitante)
                .statusCode()).isEqualTo(200);

        ResumenTickets despues = indicadores.resumen(desde, hasta);
        assertThat(despues.total()).isEqualTo(3);
        assertThat(despues.abiertos()).isEqualTo(2);
        assertThat(despues.resueltos()).as("la reapertura limpia resuelto_en").isZero();
        assertThat(despues.tiempoPromedioResolucionHoras()).isNull();
    }

    @Test
    void elCumplimientoDeSlaSoloCuentaATiempoLoResueltoAntesDeLaFechaLimite() throws Exception {
        Instant desde = Instant.now();
        Instant hasta = desde.plus(MARGEN);
        Sesion tecnico = nuevaSesion("TECNICO");
        Sesion solicitante = nuevaSesion("USUARIO");

        long aTiempo = nuevoTicket(solicitante);
        long tarde = nuevoTicket(solicitante);
        // Al segundo ticket se le vence el plazo antes de resolverlo.
        jdbc.update("UPDATE ticket SET fecha_limite_sla = creado_en + interval '1 second' WHERE id = ?", tarde);
        for (long id : List.of(aTiempo, tarde)) {
            assertThat(asignar(id, null, tecnico).statusCode()).isEqualTo(200);
            assertThat(cambiarEstado(id, "EN_PROCESO", tecnico).statusCode()).isEqualTo(200);
        }
        Thread.sleep(1500);
        for (long id : List.of(aTiempo, tarde)) {
            assertThat(cambiarEstado(id, "RESUELTO", "Hecho", tecnico).statusCode()).isEqualTo(200);
        }

        List<CumplimientoSla> cumplimiento = indicadores.cumplimientoSlaPorPrioridad(desde, hasta);

        assertThat(cumplimiento).extracting(CumplimientoSla::prioridad)
                .as("siempre las 4 prioridades, de la más a la menos urgente")
                .containsExactly(Prioridad.CRITICA, Prioridad.ALTA, Prioridad.MEDIA, Prioridad.BAJA);
        CumplimientoSla alta = cumplimiento.get(1);
        assertThat(alta.resueltos()).isEqualTo(2);
        assertThat(alta.dentroDeSla()).as("solo el que se resolvió antes de su fecha límite").isEqualTo(1);
        assertThat(alta.porcentaje()).isEqualTo(50.0);
        assertThat(cumplimiento.get(0).porcentaje()).as("sin resueltos no hay porcentaje").isNull();
    }

    @Test
    void elTopContabilizaPorActivoSinCanceladosYElRangoIncluyeDesdeYExcluyeHasta() throws Exception {
        Sesion admin = nuevaSesion("ADMIN");
        Sesion solicitante = nuevaSesion("USUARIO");
        long muchos = nuevoActivo(admin);
        long pocos = nuevoActivo(admin);
        Instant inicio = Instant.now();

        long primero = ticketConActivo(solicitante, muchos);
        long cancelado = ticketConActivo(solicitante, pocos);
        ticketConActivo(solicitante, muchos);
        assertThat(cambiarEstado(cancelado, "CANCELADO", "Duplicado", solicitante)
                .statusCode()).isEqualTo(200);
        Instant creadoPrimero = creadoEn(primero);
        Instant creadoSegundo = creadoEn(cancelado);

        List<ActivoConFallas> top = indicadores.topActivosConFallas(inicio, inicio.plus(MARGEN), 50);

        assertThat(top).extracting(ActivoConFallas::activoId).containsExactly(muchos);
        assertThat(top.get(0).tickets()).isEqualTo(2);

        // Rango semiabierto [desde, hasta): el ticket creado justo en "desde" entra; en "hasta", no.
        assertThat(indicadores.resumen(creadoPrimero, creadoPrimero.plus(MARGEN)).total())
                .as("desde es inclusivo").isEqualTo(3);
        assertThat(indicadores.resumen(inicio, creadoSegundo).total())
                .as("hasta es exclusivo: quedan fuera el segundo y el tercero").isEqualTo(1);
        assertThatThrownBy(() -> indicadores.resumen(creadoPrimero, creadoPrimero))
                .isInstanceOf(ParametroInvalidoException.class);
        assertThatThrownBy(() -> indicadores.topActivosConFallas(inicio, inicio.plus(MARGEN), 51))
                .isInstanceOf(ParametroInvalidoException.class);
    }

    // -------------------------------------------------------------- utilidades

    private long nuevoActivo(Sesion admin) throws Exception {
        String etiqueta = "QA-IND-" + UUID.randomUUID().toString().substring(0, 8);
        HttpResponse<String> respuesta = post("/api/v1/activos",
                "{\"etiquetaInventario\":\"" + etiqueta + "\",\"tipo\":\"LAPTOP\"}", admin.token());
        assertThat(respuesta.statusCode()).as("activo creado").isEqualTo(201);
        return numero(respuesta, "$.id");
    }

    private long ticketConActivo(Sesion solicitante, long activoId) throws Exception {
        HttpResponse<String> respuesta = post(TICKETS, """
                {"titulo":"Falla del equipo","descripcion":"No enciende",
                 "categoria":"EQUIPO","prioridad":"MEDIA","activoId":%d}
                """.formatted(activoId), solicitante.token());
        assertThat(respuesta.statusCode()).as("ticket con activo").isEqualTo(201);
        return JsonPath.<Number>read(respuesta.body(), "$.id").longValue();
    }

    private Instant creadoEn(long ticketId) {
        Timestamp marca = jdbc.queryForObject("SELECT creado_en FROM ticket WHERE id = ?",
                Timestamp.class, ticketId);
        return marca.toInstant();
    }
}
