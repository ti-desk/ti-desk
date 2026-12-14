package mx.edu.tidesk.ti_desk.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class ClockConfigTest {

    @Test
    void clockUsaUtc() {
        Clock clock = new ClockConfig().clock();
        assertEquals(ZoneOffset.UTC, clock.getZone());
    }

    @Test
    void clockNoDaMasPrecisionQueMicrosegundos() {
        Clock clock = new ClockConfig().clock();
        for (int i = 0; i < 1_000; i++) {
            Instant ahora = clock.instant();
            assertEquals(0, ahora.getNano() % 1_000, "PostgreSQL guarda microsegundos: " + ahora);
        }
    }
}
