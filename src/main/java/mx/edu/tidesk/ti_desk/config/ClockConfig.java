package mx.edu.tidesk.ti_desk.config;

import java.time.Clock;
import java.time.Duration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    /** Precisión de un {@code timestamptz} de PostgreSQL. */
    static final Duration PRECISION_BD = Duration.ofNanos(1_000);

    /**
     * Reloj UTC que avanza de microsegundo en microsegundo, la misma precisión con la que
     * PostgreSQL guarda las fechas. Así lo que responde la API (creadoEn, fechaLimiteSla,
     * historial, comentarios) coincide con lo que se lee después de la base (issue #101, O-05).
     */
    @Bean
    public Clock clock() {
        return Clock.tick(Clock.systemUTC(), PRECISION_BD);
    }
}
