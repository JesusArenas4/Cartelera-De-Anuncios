package com.groseritas.moderacion_service.aplicacion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Test;

import com.groseritas.moderacion_service.dominio.restriccion.FechaFinInvalidaException;
import com.groseritas.moderacion_service.dominio.restriccion.Restriccion;
import com.groseritas.moderacion_service.infraestructura.persistencia.RestriccionEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.RestriccionRepositorio;

class RestriccionServiceTest {

    private static final Instant AHORA = Instant.parse("2026-12-10T12:00:00Z");
    private final Clock reloj = Clock.fixed(AHORA, ZoneOffset.UTC);

    @Test
    void guardaRestriccionCuandoFechaFinEsFutura() {
        RestriccionRepositorio repo = mock(RestriccionRepositorio.class);
        RestriccionService servicio = new RestriccionService(repo, reloj);
        Instant fin = AHORA.plus(2, ChronoUnit.DAYS);

        Restriccion resultado = servicio.restringir("autor-1", "Incumplimiento de normas", fin);

        assertEquals("autor-1", resultado.autorId());
        assertEquals(fin, resultado.fin());
        verify(repo).save(any(RestriccionEntidad.class));
    }

    @Test
    void noGuardaCuandoFechaFinEsPasada() {
        RestriccionRepositorio repo = mock(RestriccionRepositorio.class);
        RestriccionService servicio = new RestriccionService(repo, reloj);
        Instant finPasado = AHORA.minus(1, ChronoUnit.HOURS);

        assertThrows(FechaFinInvalidaException.class,
                () -> servicio.restringir("autor-1", "Motivo", finPasado));

        verify(repo, never()).save(any());
    }
}