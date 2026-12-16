package mx.edu.tidesk.ti_desk.ticket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import mx.edu.tidesk.ti_desk.ticket.evento.ParticipanteTicket;
import mx.edu.tidesk.ti_desk.ticket.evento.TicketAsignadoEvent;
import mx.edu.tidesk.ti_desk.ticket.evento.TicketEstadoCambiadoEvent;
import mx.edu.tidesk.ti_desk.usuario.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

/**
 * Máquina de estados del ticket (RF-08): transiciones, fechas e historial.
 */
class MaquinaEstadosTicketTest {

    private static final Instant AHORA = Instant.parse("2026-11-17T15:00:00Z");

    private HistorialEstadoRepository historial;
    private MaquinaEstadosTicket maquina;
    private ApplicationEventPublisher eventos;
    private Usuario tecnico;

    @BeforeEach
    void preparar() {
        historial = mock(HistorialEstadoRepository.class);
        eventos = mock(ApplicationEventPublisher.class);
        maquina = new MaquinaEstadosTicket(historial, Clock.fixed(AHORA, ZoneOffset.UTC), eventos);
        tecnico = new Usuario();
        tecnico.setId(3L);
    }

    @Test
    void guardaElCambioEnElHistorialConAnteriorNuevoMotivoUsuarioYFecha() {
        Ticket ticket = ticketEn(EstadoTicket.ASIGNADO);

        maquina.cambiar(ticket, EstadoTicket.EN_PROCESO, tecnico, "Reviso el switch");

        ArgumentCaptor<HistorialEstado> captor = ArgumentCaptor.forClass(HistorialEstado.class);
        verify(historial).save(captor.capture());
        HistorialEstado cambio = captor.getValue();
        assertThat(cambio.getTicket()).isSameAs(ticket);
        assertThat(cambio.getEstadoAnterior()).isEqualTo(EstadoTicket.ASIGNADO);
        assertThat(cambio.getEstadoNuevo()).isEqualTo(EstadoTicket.EN_PROCESO);
        assertThat(cambio.getMotivo()).isEqualTo("Reviso el switch");
        assertThat(cambio.getUsuario()).isSameAs(tecnico);
        assertThat(cambio.getFecha()).isEqualTo(AHORA);
        assertThat(ticket.getEstado()).isEqualTo(EstadoTicket.EN_PROCESO);
    }

    @Test
    void alAsignarGuardaLaFechaDeAsignacion() {
        Ticket ticket = ticketEn(EstadoTicket.ABIERTO);

        maquina.cambiar(ticket, EstadoTicket.ASIGNADO, tecnico, null);

        assertThat(ticket.getAsignadoEn()).isEqualTo(AHORA);
    }

    @Test
    void alResolverGuardaLaFechaDeResolucion() {
        Ticket ticket = ticketEn(EstadoTicket.EN_PROCESO);

        maquina.cambiar(ticket, EstadoTicket.RESUELTO, tecnico, null);

        assertThat(ticket.getResueltoEn()).isEqualTo(AHORA);
    }

    @Test
    void alCerrarGuardaLaFechaDeCierre() {
        Ticket ticket = ticketEn(EstadoTicket.RESUELTO);

        maquina.cambiar(ticket, EstadoTicket.CERRADO, tecnico, null);

        assertThat(ticket.getCerradoEn()).isEqualTo(AHORA);
    }

    @Test
    void alReabrirUnTicketResueltoBorraLaFechaDeResolucion() {
        Ticket ticket = ticketEn(EstadoTicket.RESUELTO);
        ticket.setResueltoEn(AHORA.minusSeconds(3600));

        maquina.cambiar(ticket, EstadoTicket.EN_PROCESO, tecnico, "Volvió a fallar");

        assertThat(ticket.getResueltoEn()).isNull();
    }

    @ParameterizedTest
    @CsvSource({
            "ABIERTO,    EN_PROCESO",
            "ABIERTO,    RESUELTO",
            "ASIGNADO,   RESUELTO",
            "EN_PROCESO, CANCELADO",
            "EN_PROCESO, CERRADO",
            "EN_ESPERA,  RESUELTO",
            "RESUELTO,   CANCELADO"
    })
    void rechazaTransicionesFueraDelDiagrama(EstadoTicket actual, EstadoTicket nuevo) {
        Ticket ticket = ticketEn(actual);

        assertThatThrownBy(() -> maquina.cambiar(ticket, nuevo, tecnico, null))
                .isInstanceOf(TransicionNoPermitidaException.class)
                .hasMessageContaining("Desde " + actual + " solo se puede pasar a");
        assertThat(ticket.getEstado()).isEqualTo(actual);
        verify(historial, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = EstadoTicket.class, names = {"CERRADO", "CANCELADO"})
    void unEstadoFinalNoCambia(EstadoTicket finalizado) {
        Ticket ticket = ticketEn(finalizado);

        assertThatThrownBy(() -> maquina.cambiar(ticket, EstadoTicket.EN_PROCESO, tecnico, null))
                .isInstanceOf(TransicionNoPermitidaException.class)
                .hasMessageContaining("es final");
        verify(historial, never()).save(any());
    }

    @Test
    void rechazaPasarAlMismoEstado() {
        Ticket ticket = ticketEn(EstadoTicket.EN_PROCESO);

        assertThatThrownBy(() -> maquina.cambiar(ticket, EstadoTicket.EN_PROCESO, tecnico, null))
                .isInstanceOf(TransicionNoPermitidaException.class)
                .hasMessageContaining("ya está en EN_PROCESO");
    }

    @Test
    void registrarCreacionGuardaElPrimerRenglonSinEstadoAnterior() {
        Usuario solicitante = new Usuario();
        solicitante.setId(7L);
        Ticket ticket = ticketEn(EstadoTicket.ABIERTO);
        ticket.setSolicitante(solicitante);
        ticket.setCreadoEn(AHORA);

        maquina.registrarCreacion(ticket);

        ArgumentCaptor<HistorialEstado> captor = ArgumentCaptor.forClass(HistorialEstado.class);
        verify(historial).save(captor.capture());
        assertThat(captor.getValue().getEstadoAnterior()).isNull();
        assertThat(captor.getValue().getEstadoNuevo()).isEqualTo(EstadoTicket.ABIERTO);
        assertThat(captor.getValue().getUsuario()).isSameAs(solicitante);
        assertThat(captor.getValue().getFecha()).isEqualTo(AHORA);
    }

    private static Ticket ticketEn(EstadoTicket estado) {
        Ticket ticket = new Ticket();
        ticket.setId(15L);
        ticket.setEstado(estado);
        return ticket;
    }

    @Test
    void registrarReasignacionRepiteElEstadoYGuardaElMotivo() {
        Ticket ticket = ticketEn(EstadoTicket.EN_PROCESO);

        maquina.registrarReasignacion(ticket, tecnico, "Cambio de turno");

        ArgumentCaptor<HistorialEstado> captor = ArgumentCaptor.forClass(HistorialEstado.class);
        verify(historial).save(captor.capture());
        assertThat(captor.getValue().getEstadoAnterior()).isEqualTo(EstadoTicket.EN_PROCESO);
        assertThat(captor.getValue().getEstadoNuevo()).isEqualTo(EstadoTicket.EN_PROCESO);
        assertThat(captor.getValue().getMotivo()).isEqualTo("Cambio de turno");
        assertThat(captor.getValue().getFecha()).isEqualTo(AHORA);
        assertThat(ticket.getEstado()).isEqualTo(EstadoTicket.EN_PROCESO);
    }

    // ---- Sprint 4: eventos de aplicación para notificaciones (RF-12) ----

    @Test
    void alCambiarDeEstadoPublicaElEventoConLosDatosParaElCorreo() {
        Ticket ticket = ticketConDatos(EstadoTicket.EN_PROCESO);
        ticket.setTecnico(tecnico);

        maquina.cambiar(ticket, EstadoTicket.RESUELTO, tecnico, "Se cambió el cable");

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(eventos).publishEvent(captor.capture());
        assertThat(captor.getAllValues()).hasSize(1);
        TicketEstadoCambiadoEvent evento = (TicketEstadoCambiadoEvent) captor.getValue();
        assertThat(evento.ticketId()).isEqualTo(15L);
        assertThat(evento.folio()).isEqualTo("TID-2026-00015");
        assertThat(evento.titulo()).isEqualTo("No hay red en el aula 3");
        assertThat(evento.estadoAnterior()).isEqualTo(EstadoTicket.EN_PROCESO);
        assertThat(evento.estadoNuevo()).isEqualTo(EstadoTicket.RESUELTO);
        assertThat(evento.motivo()).isEqualTo("Se cambió el cable");
        assertThat(evento.autorId()).isEqualTo(3L);
        assertThat(evento.solicitante())
                .isEqualTo(new ParticipanteTicket(7L, "Ana", "ana@mixteco.utm.mx"));
        assertThat(evento.tecnico().email()).isEqualTo("tecnico@mixteco.utm.mx");
        assertThat(evento.fecha()).isEqualTo(AHORA);
    }

    @Test
    void alAsignarPublicaElCambioDeEstadoYLaAsignacionAlTecnico() {
        Ticket ticket = ticketConDatos(EstadoTicket.ABIERTO);
        ticket.setTecnico(tecnico);

        maquina.cambiar(ticket, EstadoTicket.ASIGNADO, tecnico, null);

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(eventos, times(2)).publishEvent(captor.capture());
        assertThat(captor.getAllValues().get(0)).isInstanceOf(TicketEstadoCambiadoEvent.class);
        TicketAsignadoEvent asignado = (TicketAsignadoEvent) captor.getAllValues().get(1);
        assertThat(asignado.ticketId()).isEqualTo(15L);
        assertThat(asignado.reasignacion()).isFalse();
        assertThat(asignado.tecnico())
                .isEqualTo(new ParticipanteTicket(3L, "Técnico", "tecnico@mixteco.utm.mx"));
        assertThat(asignado.prioridad()).isEqualTo(Prioridad.ALTA);
        assertThat(asignado.fechaLimiteSla()).isEqualTo(AHORA.plusSeconds(24 * 3600));
        assertThat(asignado.autorId()).isEqualTo(3L);
        assertThat(asignado.fecha()).isEqualTo(AHORA);
    }

    @Test
    void alReasignarPublicaSoloLaAsignacionMarcadaComoReasignacion() {
        Usuario admin = new Usuario();
        admin.setId(1L);
        Ticket ticket = ticketConDatos(EstadoTicket.EN_PROCESO);
        ticket.setTecnico(tecnico);

        maquina.registrarReasignacion(ticket, admin, "Cambio de turno");

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(eventos).publishEvent(captor.capture());
        TicketAsignadoEvent asignado = (TicketAsignadoEvent) captor.getValue();
        assertThat(asignado.reasignacion()).isTrue();
        assertThat(asignado.tecnico().id()).isEqualTo(3L);
        assertThat(asignado.motivo()).isEqualTo("Cambio de turno");
        assertThat(asignado.autorId()).isEqualTo(1L);
    }

    @Test
    void unCambioHechoPorElSistemaPublicaElEventoSinAutor() {
        Ticket ticket = ticketConDatos(EstadoTicket.RESUELTO);

        maquina.cambiar(ticket, EstadoTicket.CERRADO, null, "Cierre automático");

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(eventos).publishEvent(captor.capture());
        TicketEstadoCambiadoEvent evento = (TicketEstadoCambiadoEvent) captor.getValue();
        assertThat(evento.autorId()).isNull();
        assertThat(evento.tecnico()).isNull();
    }

    @Test
    void unaTransicionRechazadaNoPublicaNingunEvento() {
        Ticket ticket = ticketConDatos(EstadoTicket.CERRADO);

        assertThatThrownBy(() -> maquina.cambiar(ticket, EstadoTicket.EN_PROCESO, tecnico, null))
                .isInstanceOf(TransicionNoPermitidaException.class);
        verifyNoInteractions(eventos);
    }

    @Test
    void laCreacionNoPublicaEventos() {
        Ticket ticket = ticketConDatos(EstadoTicket.ABIERTO);
        ticket.setCreadoEn(AHORA);

        maquina.registrarCreacion(ticket);

        verifyNoInteractions(eventos);
    }

    private Ticket ticketConDatos(EstadoTicket estado) {
        Usuario solicitante = new Usuario();
        solicitante.setId(7L);
        solicitante.setNombre("Ana");
        solicitante.setEmail("ana@mixteco.utm.mx");
        tecnico.setNombre("Técnico");
        tecnico.setEmail("tecnico@mixteco.utm.mx");

        Ticket ticket = ticketEn(estado);
        ticket.setFolio("TID-2026-00015");
        ticket.setTitulo("No hay red en el aula 3");
        ticket.setPrioridad(Prioridad.ALTA);
        ticket.setFechaLimiteSla(AHORA.plusSeconds(24 * 3600));
        ticket.setSolicitante(solicitante);
        return ticket;
    }
}
