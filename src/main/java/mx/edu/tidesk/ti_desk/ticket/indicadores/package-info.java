/**
 * Consultas de indicadores del módulo de tickets (Sprint 4), para el dashboard de RF-15.
 *
 * <p>{@link mx.edu.tidesk.ti_desk.ticket.indicadores.IndicadoresTicketService} es la entrada:
 * el {@code DashboardService} la llama y arma la respuesta del endpoint. Cada método hace una
 * sola consulta agregada en PostgreSQL (sin N+1), filtrada por fecha de creación del ticket.
 *
 * <p>El acceso solo para ADMIN se valida en el controlador del dashboard.
 */
package mx.edu.tidesk.ti_desk.ticket.indicadores;
