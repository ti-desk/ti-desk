package mx.edu.tidesk.ti_desk.sla;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;

import mx.edu.tidesk.ti_desk.ticket.EstadoTicket;
import mx.edu.tidesk.ti_desk.ticket.Prioridad;
import mx.edu.tidesk.ti_desk.ticket.Ticket;
import mx.edu.tidesk.ti_desk.ticket.TicketRepository;
import mx.edu.tidesk.ti_desk.usuario.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * RF-11: marcas de vencido y en riesgo con tiempo fijo. Plazo de los tickets de prueba: 48 h,
 * así que el 80 % cae a las 38 h 24 min.
 */
class RevisorSlaJobTest {

    private static final Instant AHORA = Instant.parse("2026-11-16T10:00:00Z");
    private static final Duration PLAZO = Duration.ofHours(48);

    private TicketRepository tickets;
    private ApplicationEventPublisher eventos;
    private RevisorSlaJob revisor;

    @BeforeEach
    void preparar() {
        tickets = mock(TicketRepository.class);
        CalculadoraSla calculadora = new CalculadoraSla(
                Clock.fixed(AHORA, ZoneOffset.UTC), mock(PoliticaSlaRepository.class));
        eventos = mock(ApplicationEventPublisher.class);
        revisor = new RevisorSlaJob(tickets, calculadora, eventos);
    }

    @Test
    void marcaVencidoElTicketQueYaPasoSuFechaLimite() {
        Ticket ticket = ticketCreadoHace(Duration.ofHours(49));
        pendientes(ticket);

        int actualizados = revisor.revisarTickets();

        assertThat(actualizados).isEqualTo(1);
        assertThat(ticket.isSlaVencido()).isTrue();
        assertThat(ticket.isSlaEnRiesgo()).isFalse();
        verify(tickets).saveAndFlush(ticket);
    }

    @Test
    void marcaEnRiesgoElTicketQueConsumioElOchentaPorCiento() {
        Ticket ticket = ticketCreadoHace(Duration.ofHours(38).plusMinutes(24));
        pendientes(ticket);

        int actualizados = revisor.revisarTickets();

        assertThat(actualizados).isEqualTo(1);
        assertThat(ticket.isSlaVencido()).isFalse();
        assertThat(ticket.isSlaEnRiesgo()).isTrue();
        verify(tickets).saveAndFlush(ticket);
    }

    @Test
    void noTocaElTicketQueTodaviaVaEnTiempo() {
        Ticket ticket = ticketCreadoHace(Duration.ofHours(38).plusMinutes(23));
        pendientes(ticket);

        int actualizados = revisor.revisarTickets();

        assertThat(actualizados).isZero();
        assertThat(ticket.isSlaVencido()).isFalse();
        assertThat(ticket.isSlaEnRiesgo()).isFalse();
        verify(tickets, never()).saveAndFlush(any(Ticket.class));
    }

    @Test
    void enElSegundoExactoDelLimiteSigueEnRiesgoPeroNoVencido() {
        Ticket ticket = ticketCreadoHace(PLAZO);
        pendientes(ticket);

        revisor.revisarTickets();

        assertThat(ticket.isSlaVencido()).isFalse();
        assertThat(ticket.isSlaEnRiesgo()).isTrue();
    }

    @Test
    void unTicketYaEnRiesgoQueSigueIgualNoSeVuelveAGuardar() {
        Ticket ticket = ticketCreadoHace(Duration.ofHours(40));
        ticket.setSlaEnRiesgo(true);
        pendientes(ticket);

        int actualizados = revisor.revisarTickets();

        assertThat(actualizados).isZero();
        verify(tickets, never()).saveAndFlush(any(Ticket.class));
    }

    @Test
    void unTicketEnRiesgoQueYaVencioPasaAVencidoYPierdeElRiesgo() {
        Ticket ticket = ticketCreadoHace(Duration.ofHours(50));
        ticket.setSlaEnRiesgo(true);
        pendientes(ticket);

        revisor.revisarTickets();

        assertThat(ticket.isSlaVencido()).isTrue();
        assertThat(ticket.isSlaEnRiesgo()).isFalse();
    }

    @Test
    void siUnTicketCambioAlMismoTiempoSeSaltaYSeSiguenRevisandoLosDemas() {
        Ticket conflicto = ticketCreadoHace(Duration.ofHours(49));
        conflicto.setId(1L);
        Ticket normal = ticketCreadoHace(Duration.ofHours(60));
        normal.setId(2L);
        pendientes(conflicto, normal);
        when(tickets.saveAndFlush(conflicto))
                .thenThrow(new ObjectOptimisticLockingFailureException(Ticket.class, 1L));

        int actualizados = revisor.revisarTickets();

        assertThat(actualizados).isEqualTo(1);
        verify(tickets).saveAndFlush(normal);
    }

    @Test
    void publicaElEventoDeSlaVencidoConLosDatosDeContacto() {
        Ticket ticket = ticketCreadoHace(Duration.ofHours(49));
        ticket.setTitulo("Proyector sin imagen");
        ticket.setPrioridad(Prioridad.ALTA);
        ticket.setSolicitante(usuario(1L, "Ana", "ana@unistmo.edu.mx"));
        ticket.setTecnico(usuario(2L, "Luis", "luis@unistmo.edu.mx"));
        pendientes(ticket);

        revisor.revisarTickets();

        ArgumentCaptor<TicketSlaVencidoEvent> captor =
                ArgumentCaptor.forClass(TicketSlaVencidoEvent.class);
        verify(eventos).publishEvent(captor.capture());
        TicketSlaVencidoEvent evento = captor.getValue();
        assertThat(evento.folio()).isEqualTo("TID-2026-00010");
        assertThat(evento.prioridad()).isEqualTo(Prioridad.ALTA);
        assertThat(evento.fechaLimiteSla()).isEqualTo(ticket.getFechaLimiteSla());
        assertThat(evento.tecnico().email()).isEqualTo("luis@unistmo.edu.mx");
        assertThat(evento.solicitante().email()).isEqualTo("ana@unistmo.edu.mx");
    }

    @Test
    void noPublicaEventoSiElTicketSoloQuedoEnRiesgo() {
        pendientes(ticketCreadoHace(Duration.ofHours(38).plusMinutes(24)));

        revisor.revisarTickets();

        verify(eventos, never()).publishEvent(any(Object.class));
    }

    @Test
    void noPublicaEventoSiNoSePudoGuardarElTicket() {
        Ticket ticket = ticketCreadoHace(Duration.ofHours(49));
        pendientes(ticket);
        when(tickets.saveAndFlush(ticket))
                .thenThrow(new ObjectOptimisticLockingFailureException(Ticket.class, 10L));

        revisor.revisarTickets();

        verify(eventos, never()).publishEvent(any(Object.class));
    }

    @Test
    void siFallaLaPublicacionElJobSigueConLosDemasTickets() {
        Ticket primero = ticketCreadoHace(Duration.ofHours(49));
        Ticket segundo = ticketCreadoHace(Duration.ofHours(50));
        pendientes(primero, segundo);
        doThrow(new IllegalStateException("sin listener")).when(eventos).publishEvent(any(Object.class));

        int actualizados = revisor.revisarTickets();

        assertThat(actualizados).isEqualTo(2);
        assertThat(segundo.isSlaVencido()).isTrue();
    }

    @Test
    void soloPideLosTicketsConEstadoNoFinal() {
        pendientes();

        revisor.revisarTickets();

        verify(tickets).findPendientesDeRevisionSla(
                EnumSet.of(EstadoTicket.RESUELTO, EstadoTicket.CERRADO, EstadoTicket.CANCELADO));
    }

    @Test
    void correCadaCincoMinutosPorDefecto() throws NoSuchMethodException {
        Scheduled programacion = RevisorSlaJob.class.getMethod("revisar").getAnnotation(Scheduled.class);

        assertThat(programacion).isNotNull();
        assertThat(programacion.fixedDelayString()).contains("PT5M");
    }

    private void pendientes(Ticket... lista) {
        when(tickets.findPendientesDeRevisionSla(any())).thenReturn(List.of(lista));
    }

    private static Usuario usuario(Long id, String nombre, String email) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setNombre(nombre);
        usuario.setEmail(email);
        return usuario;
    }

    private static Ticket ticketCreadoHace(Duration antiguedad) {
        Ticket ticket = new Ticket();
        ticket.setId(10L);
        ticket.setFolio("TID-2026-00010");
        ticket.setEstado(EstadoTicket.EN_PROCESO);
        ticket.setCreadoEn(AHORA.minus(antiguedad));
        ticket.setFechaLimiteSla(ticket.getCreadoEn().plus(PLAZO));
        return ticket;
    }
}
