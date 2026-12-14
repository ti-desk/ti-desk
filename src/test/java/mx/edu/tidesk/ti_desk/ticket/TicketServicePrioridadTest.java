package mx.edu.tidesk.ti_desk.ticket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;

import mx.edu.tidesk.ti_desk.activo.ActivoRepository;
import mx.edu.tidesk.ti_desk.comentario.ComentarioRepository;
import mx.edu.tidesk.ti_desk.comun.AccionNoPermitidaException;
import mx.edu.tidesk.ti_desk.comun.RecursoNoEncontradoException;
import mx.edu.tidesk.ti_desk.sla.CalculadoraSla;
import mx.edu.tidesk.ti_desk.sla.PoliticaSla;
import mx.edu.tidesk.ti_desk.sla.PoliticaSlaRepository;
import mx.edu.tidesk.ti_desk.ticket.dto.CambiarPrioridadRequest;
import mx.edu.tidesk.ti_desk.ticket.dto.TicketResponse;
import mx.edu.tidesk.ti_desk.usuario.Rol;
import mx.edu.tidesk.ti_desk.usuario.Usuario;
import mx.edu.tidesk.ti_desk.usuario.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * RF-10: recálculo de la fecha límite de SLA al cambiar la prioridad, con tiempo fijo.
 */
class TicketServicePrioridadTest {

    private static final Instant AHORA = Instant.parse("2026-11-16T10:00:00Z");
    private static final Map<Prioridad, Long> HORAS = Map.of(
            Prioridad.CRITICA, 4L, Prioridad.ALTA, 24L, Prioridad.MEDIA, 48L, Prioridad.BAJA, 72L);

    private TicketRepository tickets;
    private TicketService servicio;

    @BeforeEach
    void preparar() {
        tickets = mock(TicketRepository.class);
        PoliticaSlaRepository politicas = mock(PoliticaSlaRepository.class);
        HistorialEstadoRepository historial = mock(HistorialEstadoRepository.class);
        Clock reloj = Clock.fixed(AHORA, ZoneOffset.UTC);
        servicio = new TicketService(tickets, mock(UsuarioRepository.class),
                mock(ActivoRepository.class), new CalculadoraSla(reloj, politicas),
                mock(GeneradorFolio.class), new MaquinaEstadosTicket(historial, reloj, evento -> { }),
                mock(ComentarioRepository.class), historial, reloj);

        when(tickets.saveAndFlush(any(Ticket.class))).thenAnswer(inv -> inv.getArgument(0));
        for (Prioridad p : Prioridad.values()) {
            when(politicas.findById(p)).thenReturn(Optional.of(politica(p)));
        }
    }

    @Test
    void alSubirDeBajaAAltaElPlazoSeCuentaDesdeLaCreacion() {
        Ticket ticket = ticketCreadoHace(Duration.ofHours(10), Prioridad.BAJA);
        when(tickets.findById(15L)).thenReturn(Optional.of(ticket));

        TicketResponse respuesta = servicio.cambiarPrioridad(
                15L, new CambiarPrioridadRequest(Prioridad.ALTA), Rol.ADMIN);

        // ALTA son 24 h desde la creación: faltan 14 h, no 24.
        assertThat(ticket.getPrioridad()).isEqualTo(Prioridad.ALTA);
        assertThat(ticket.getFechaLimiteSla()).isEqualTo(ticket.getCreadoEn().plus(Duration.ofHours(24)));
        assertThat(ticket.getFechaLimiteSla()).isEqualTo(AHORA.plus(Duration.ofHours(14)));
        assertThat(respuesta.fechaLimiteSla()).isEqualTo(ticket.getFechaLimiteSla());
        assertThat(ticket.isSlaVencido()).isFalse();
        assertThat(ticket.isSlaEnRiesgo()).isFalse();
    }

    @Test
    void siElNuevoPlazoYaPasoElTicketQuedaVencido() {
        Ticket ticket = ticketCreadoHace(Duration.ofHours(30), Prioridad.MEDIA);
        when(tickets.findById(15L)).thenReturn(Optional.of(ticket));

        servicio.cambiarPrioridad(15L, new CambiarPrioridadRequest(Prioridad.ALTA), Rol.ADMIN);

        // ALTA vencía a las 24 h y ya van 30.
        assertThat(ticket.getFechaLimiteSla()).isEqualTo(AHORA.minus(Duration.ofHours(6)));
        assertThat(ticket.isSlaVencido()).isTrue();
        assertThat(ticket.isSlaEnRiesgo()).isFalse();
    }

    @Test
    void siSeConsumioElOchentaPorCientoDelNuevoPlazoQuedaEnRiesgo() {
        Ticket ticket = ticketCreadoHace(Duration.ofHours(20), Prioridad.BAJA);
        when(tickets.findById(15L)).thenReturn(Optional.of(ticket));

        servicio.cambiarPrioridad(15L, new CambiarPrioridadRequest(Prioridad.ALTA), Rol.ADMIN);

        // 20 h de 24 h es más del 80 %.
        assertThat(ticket.isSlaVencido()).isFalse();
        assertThat(ticket.isSlaEnRiesgo()).isTrue();
    }

    @Test
    void alBajarLaPrioridadSeAmpliaElPlazoYSeQuitaElVencido() {
        Ticket ticket = ticketCreadoHace(Duration.ofHours(30), Prioridad.ALTA);
        ticket.setSlaVencido(true);
        when(tickets.findById(15L)).thenReturn(Optional.of(ticket));

        servicio.cambiarPrioridad(15L, new CambiarPrioridadRequest(Prioridad.MEDIA), Rol.ADMIN);

        // MEDIA son 48 h desde la creación: faltan 18 h.
        assertThat(ticket.getFechaLimiteSla()).isEqualTo(AHORA.plus(Duration.ofHours(18)));
        assertThat(ticket.isSlaVencido()).isFalse();
    }

    @Test
    void conLaMismaPrioridadNoSeRecalculaNiSeGuarda() {
        Ticket ticket = ticketCreadoHace(Duration.ofHours(10), Prioridad.ALTA);
        Instant limiteAntes = ticket.getFechaLimiteSla();
        when(tickets.findById(15L)).thenReturn(Optional.of(ticket));

        servicio.cambiarPrioridad(15L, new CambiarPrioridadRequest(Prioridad.ALTA), Rol.ADMIN);

        assertThat(ticket.getFechaLimiteSla()).isEqualTo(limiteAntes);
        verify(tickets, never()).saveAndFlush(any(Ticket.class));
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"USUARIO", "TECNICO"})
    void soloUnAdminPuedeCambiarLaPrioridad(Rol rol) {
        assertThatThrownBy(() -> servicio.cambiarPrioridad(
                15L, new CambiarPrioridadRequest(Prioridad.ALTA), rol))
                .isInstanceOf(AccionNoPermitidaException.class);
        verify(tickets, never()).saveAndFlush(any(Ticket.class));
    }

    @Test
    void siElTicketNoExisteResponde404() {
        when(tickets.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.cambiarPrioridad(
                99L, new CambiarPrioridadRequest(Prioridad.ALTA), Rol.ADMIN))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    private static PoliticaSla politica(Prioridad prioridad) {
        PoliticaSla politica = new PoliticaSla();
        politica.setPrioridad(prioridad);
        politica.setHorasPrimeraRespuesta(BigDecimal.ONE);
        politica.setHorasResolucion(BigDecimal.valueOf(HORAS.get(prioridad)));
        return politica;
    }

    private static Ticket ticketCreadoHace(Duration antiguedad, Prioridad prioridad) {
        Usuario solicitante = new Usuario();
        solicitante.setId(7L);
        Ticket ticket = new Ticket();
        ticket.setId(15L);
        ticket.setFolio("TID-2026-00015");
        ticket.setTitulo("Sin red");
        ticket.setDescripcion("No hay red en el laboratorio");
        ticket.setCategoria(Categoria.RED);
        ticket.setPrioridad(prioridad);
        ticket.setEstado(EstadoTicket.EN_PROCESO);
        ticket.setSolicitante(solicitante);
        ticket.setCreadoEn(AHORA.minus(antiguedad));
        ticket.setFechaLimiteSla(ticket.getCreadoEn().plus(Duration.ofHours(HORAS.get(prioridad))));
        return ticket;
    }
}
