package com.groseritas.moderacion_service.dominio.restriccion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Test;

class RestringirAutorTest {

    private static final Instant AHORA = Instant.parse("2026-12-10T12:00:00Z");

    @Test
    void creaRestriccionConFechaFutura() {
        Instant fin = AHORA.plus(3, ChronoUnit.DAYS);

        Restriccion r = Restriccion.crear("autor-1", "Spam reiterado", fin, AHORA);

        assertEquals("autor-1", r.autorId());
        assertEquals("Spam reiterado", r.motivo());
        assertEquals(fin, r.fin());
        assertTrue(r.vigenteEn(AHORA));
        assertFalse(r.vigenteEn(fin));
    }

    @Test
    void rechazaFechaNula() {
        assertThrows(FechaFinInvalidaException.class,
                () -> Restriccion.crear("autor-1", "Spam", null, AHORA));
    }

    @Test
    void rechazaFechaPasadaOIgualAlAhora() {
        assertThrows(FechaFinInvalidaException.class,
                () -> Restriccion.crear("autor-1", "Spam", AHORA, AHORA));
        assertThrows(FechaFinInvalidaException.class,
                () -> Restriccion.crear("autor-1", "Spam", AHORA.minus(1, ChronoUnit.MINUTES), AHORA));
    }
}