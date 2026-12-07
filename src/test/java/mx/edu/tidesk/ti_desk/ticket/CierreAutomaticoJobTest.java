package mx.edu.tidesk.ti_desk.ticket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * RF-09: cierre automático con tiempo fijo. El plazo es de 5 días desde que el ticket pasó a
 * RESUELTO.
 */
class CierreAutomaticoJobTest {

    private static final Instant AHORA = Instant.parse("2026-12-10T12:00:00Z");
    private static final Duration PLAZO = Duration.ofDays(5);

    private TicketRepository tickets;
    private MaquinaEstadosTicket maquina;
    private CierreAutomaticoJob job;

    @BeforeEach
    void preparar() {
        tickets = mock(TicketRepository.class);
        maquina = mock(MaquinaEstadosTicket.class);
        job = new CierreAutomaticoJob(tickets, maquina, mock(PlatformTransactionManager.class),
                Clock.fixed(AHORA, ZoneOffset.UTC), PLAZO);
    }

    @Test
    void cierraElTicketResueltoHaceMasDeCincoDias() {
        Ticket ticket = resueltoHace(Duration.ofDays(5).plusSeconds(1), 10L);
        existen(ticket);

        int cerrados = job.cerrarVencidos();

        assertThat(cerrados).isEqualTo(1);
        verify(maquina).cambiar(eq(ticket), eq(EstadoTicket.CERRADO), isNull(), anyString());
        verify(tickets).saveAndFlush(ticket);
    }

    @Test
    void pideSoloLosResueltosHastaElLimiteDeCincoDias() {
        when(tickets.findIdsEnEstadoResueltosHasta(any(), any())).thenReturn(List.of());

        int cerrados = job.cerrarVencidos();

        assertThat(cerrados).isZero();
        verify(tickets).findIdsEnEstadoResueltosHasta(EstadoTicket.RESUELTO, AHORA.minus(PLAZO));
    }

    @Test
    void elLimiteExactoDeCincoDiasYaSeCierra() {
        Ticket ticket = resueltoHace(PLAZO, 10L);
        existen(ticket);

        assertThat(job.cerrarVencidos()).isEqualTo(1);
    }

    @Test
    void noCierraSiElTicketSeReabrioDespuesDeLeerLaLista() {
        Ticket ticket = resueltoHace(Duration.ofDays(6), 10L);
        existen(ticket);
        ticket.setEstado(EstadoTicket.EN_PROCESO);
        ticket.setResueltoEn(null);

        assertThat(job.cerrarVencidos()).isZero();
        verify(maquina, never()).cambiar(any(), any(), any(), any());
        verify(tickets, never()).saveAndFlush(any());
    }

    @Test
    void noCierraSiAlguienYaLoCerroDespuesDeLeerLaLista() {
        Ticket ticket = resueltoHace(Duration.ofDays(6), 10L);
        existen(ticket);
        ticket.setEstado(EstadoTicket.CERRADO);

        assertThat(job.cerrarVencidos()).isZero();
        verify(maquina, never()).cambiar(any(), any(), any(), any());
    }

    @Test
    void siUnTicketCambiaAlMismoTiempoSeSaltaYSigueConLosDemas() {
        Ticket conflicto = resueltoHace(Duration.ofDays(6), 10L);
        Ticket normal = resueltoHace(Duration.ofDays(7), 11L);
        existen(conflicto, normal);
        doThrow(new ObjectOptimisticLockingFailureException(Ticket.class, 10L))
                .when(maquina).cambiar(eq(conflicto), any(), any(), any());

        int cerrados = job.cerrarVencidos();

        assertThat(cerrados).isEqualTo(1);
        verify(tickets).saveAndFlush(normal);
        verify(tickets, never()).saveAndFlush(conflicto);
    }

    @Test
    void siUnTicketFallaConOtroErrorSigueConLosDemas() {
        Ticket falla = resueltoHace(Duration.ofDays(6), 10L);
        Ticket normal = resueltoHace(Duration.ofDays(7), 11L);
        existen(falla, normal);
        doThrow(new IllegalStateException("fallo de prueba"))
                .when(maquina).cambiar(eq(falla), any(), any(), any());

        assertThat(job.cerrarVencidos()).isEqualTo(1);
        verify(tickets).saveAndFlush(normal);
    }

    @Test
    void elMotivoDelHistorialDiceQueFueAutomaticoYElPlazo() {
        Ticket ticket = resueltoHace(Duration.ofDays(6), 10L);
        existen(ticket);

        job.cerrarVencidos();

        verify(maquina).cambiar(ticket, EstadoTicket.CERRADO, null,
                "Cierre automático: el ticket llevaba 5 días resuelto sin respuesta del solicitante");
    }

    @Test
    void correCadaHoraPorOmisionYSeConfiguraPorPropiedades() throws Exception {
        Scheduled programacion = CierreAutomaticoJob.class.getMethod("cerrar")
                .getAnnotation(Scheduled.class);

        assertThat(programacion).isNotNull();
        assertThat(programacion.fixedDelayString())
                .isEqualTo("${tidesk.cierre-automatico.intervalo:PT1H}");
        assertThat(programacion.initialDelayString())
                .isEqualTo("${tidesk.cierre-automatico.retraso-inicial:PT2M}");
    }

    /** El repositorio devuelve los ids y, al buscar cada uno, el ticket completo. */
    private void existen(Ticket... encontrados) {
        when(tickets.findIdsEnEstadoResueltosHasta(any(), any()))
                .thenReturn(java.util.Arrays.stream(encontrados).map(Ticket::getId).toList());
        for (Ticket ticket : encontrados) {
            when(tickets.findById(ticket.getId())).thenReturn(Optional.of(ticket));
        }
    }

    private static Ticket resueltoHace(Duration antiguedad, Long id) {
        Ticket ticket = new Ticket();
        ticket.setId(id);
        ticket.setFolio("TID-2026-" + String.format("%05d", id));
        ticket.setEstado(EstadoTicket.RESUELTO);
        ticket.setResueltoEn(AHORA.minus(antiguedad));
        return ticket;
    }
}
