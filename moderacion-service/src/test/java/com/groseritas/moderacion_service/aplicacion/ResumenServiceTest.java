package com.groseritas.moderacion_service.aplicacion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.groseritas.moderacion_service.dominio.caso.EstadoCaso;
import com.groseritas.moderacion_service.dto.ResumenResponse;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoRepositorio;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoRepositorio.ConteoPorEstado;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoRepositorio.ConteoPorMotivo;
import com.groseritas.moderacion_service.infraestructura.persistencia.RegistroDecisionRepositorio;
import com.groseritas.moderacion_service.infraestructura.persistencia.RegistroDecisionRepositorio.TiemposResolucion;

class ResumenServiceTest {

    @Test
    void sinDatosRespondeEnCeroSinError() {
        CasoRepositorio casos = mock(CasoRepositorio.class);
        RegistroDecisionRepositorio registro = mock(RegistroDecisionRepositorio.class);
        when(casos.contarPorEstado()).thenReturn(List.of());
        when(casos.contarPorMotivo()).thenReturn(List.of());
        when(registro.count()).thenReturn(0L);
        when(registro.tiemposDeResolucion()).thenReturn(List.of());

        ResumenResponse resumen = new ResumenService(casos, registro).obtenerResumen();

        assertEquals(0, resumen.totalCasos());
        assertEquals(0, resumen.pendientes());
        assertEquals(0, resumen.resueltos());
        assertEquals(0, resumen.totalDecisiones());
        assertEquals(0.0, resumen.tiempoPromedioResolucionMinutos());
        assertTrue(resumen.porMotivo().isEmpty());
    }

    @Test
    void calculaTotalesPorEstadoMotivoYTiempoPromedio() {
        CasoRepositorio casos = mock(CasoRepositorio.class);
        RegistroDecisionRepositorio registro = mock(RegistroDecisionRepositorio.class);

        when(casos.contarPorEstado()).thenReturn(List.of(
                estado(EstadoCaso.PENDIENTE, 3),
                estado(EstadoCaso.RESUELTO, 2)));
        when(casos.contarPorMotivo()).thenReturn(List.of(
                motivo("Spam", 4),
                motivo("Contenido ofensivo", 1)));
        when(registro.count()).thenReturn(2L);

        Instant base = Instant.parse("2026-12-10T10:00:00Z");
        when(registro.tiemposDeResolucion()).thenReturn(List.of(
                tiempo(base, base.plusSeconds(600)),   // 10 min
                tiempo(base, base.plusSeconds(1800)))); // 30 min -> promedio 20 min

        ResumenResponse resumen = new ResumenService(casos, registro).obtenerResumen();

        assertEquals(5, resumen.totalCasos());
        assertEquals(3, resumen.pendientes());
        assertEquals(2, resumen.resueltos());
        assertEquals(2, resumen.totalDecisiones());
        assertEquals(20.0, resumen.tiempoPromedioResolucionMinutos());
        assertEquals(2, resumen.porMotivo().size());
        assertEquals("Spam", resumen.porMotivo().get(0).motivo());
        assertEquals(4, resumen.porMotivo().get(0).cantidad());
    }

    private static ConteoPorEstado estado(EstadoCaso estado, long total) {
        return new ConteoPorEstado() {
            @Override
            public EstadoCaso getEstado() {
                return estado;
            }

            @Override
            public long getTotal() {
                return total;
            }
        };
    }

    private static ConteoPorMotivo motivo(String motivo, long total) {
        return new ConteoPorMotivo() {
            @Override
            public String getMotivo() {
                return motivo;
            }

            @Override
            public long getTotal() {
                return total;
            }
        };
    }

    private static TiemposResolucion tiempo(Instant creadoEn, Instant resueltoEn) {
        return new TiemposResolucion() {
            @Override
            public Instant getCreadoEn() {
                return creadoEn;
            }

            @Override
            public Instant getResueltoEn() {
                return resueltoEn;
            }
        };
    }
}