package mx.edu.tidesk.ti_desk.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Activa las tareas programadas (@Scheduled). Se puede apagar con
 * tidesk.sla.revisor.activo=false, por ejemplo en las pruebas de integración.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "tidesk.sla.revisor.activo", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
