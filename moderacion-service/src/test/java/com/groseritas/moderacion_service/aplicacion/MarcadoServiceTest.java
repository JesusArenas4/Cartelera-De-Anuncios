package com.groseritas.moderacion_service.aplicacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.groseritas.moderacion_service.dominio.caso.EstadoCaso;
import com.groseritas.moderacion_service.dominio.caso.Evidencia;
import com.groseritas.moderacion_service.event.PublicacionCreadaEvent;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoRepositorio;
import com.groseritas.moderacion_service.infraestructura.persistencia.EventoProcesadoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.EventoProcesadoRepositorio;
import com.groseritas.moderacion_service.infraestructura.persistencia.ReglaMarcadoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.ReglaMarcadoRepositorio;

@ExtendWith(MockitoExtension.class)
class MarcadoServiceTest {

    static final Instant AHORA = Instant.parse("2026-12-06T15:00:00Z");

    @Mock
    private ReglaMarcadoRepositorio reglas;
    @Mock
    private CasoRepositorio casos;
    @Mock
    private EventoProcesadoRepositorio eventos;

    private MarcadoService servicio;

    @BeforeEach
    void preparar() {
        servicio = new MarcadoService(reglas, casos, eventos, Clock.fixed(AHORA, ZoneOffset.UTC));
    }

    @Test
    void conCoincidenciaCreaUnCasoPendienteConLaEvidencia() {
        when(reglas.findByActivaTrue()).thenReturn(List.of(new ReglaMarcadoEntidad("R-001", "estafa", "fraude", true)));

        var resultado = servicio.marcar(evento(10L, "Celular barato", "No es estafa, lo juro"));

        assertThat(resultado).isEqualTo(MarcadoService.Resultado.CASO_CREADO);
        ArgumentCaptor<CasoEntidad> caso = ArgumentCaptor.forClass(CasoEntidad.class);
        verify(casos).save(caso.capture());
        assertThat(caso.getValue().getPublicacionId()).isEqualTo(10L);
        assertThat(caso.getValue().getAutorId()).isEqualTo("autor-1");
        assertThat(caso.getValue().getEstado()).isEqualTo(EstadoCaso.PENDIENTE);
        assertThat(caso.getValue().getCreadoEn()).isEqualTo(AHORA);
        // Título + "\n" + cuerpo: "Celular barato\nNo es " ocupa 21 caracteres.
        assertThat(caso.getValue().getTexto()).isEqualTo("Celular barato\nNo es estafa, lo juro");
        assertThat(caso.getValue().getEvidencias())
                .containsExactly(new Evidencia("R-001", "estafa", "fraude", 21, 27));
    }

    @Test
    void sinCoincidenciasNoCreaCasoPeroRegistraElEvento() {
        when(reglas.findByActivaTrue()).thenReturn(List.of(new ReglaMarcadoEntidad("R-001", "estafa", "fraude", true)));

        var resultado = servicio.marcar(evento(11L, "Vendo libro", "Cálculo de Stewart"));

        assertThat(resultado).isEqualTo(MarcadoService.Resultado.SIN_COINCIDENCIAS);
        verify(casos, never()).save(any());
        verify(eventos).save(any(EventoProcesadoEntidad.class));
    }

    @Test
    void unEventoRepetidoNoSeProcesaDosVeces() {
        when(eventos.existsById("PublicacionCreada:12")).thenReturn(true);

        var resultado = servicio.marcar(evento(12L, "Estafa", "estafa"));

        assertThat(resultado).isEqualTo(MarcadoService.Resultado.DUPLICADO);
        verify(casos, never()).save(any());
        verify(eventos, never()).save(any());
    }

    @Test
    void variasCoincidenciasQuedanEnUnSoloCaso() {
        when(reglas.findByActivaTrue()).thenReturn(List.of(
                new ReglaMarcadoEntidad("R-001", "estafa", "fraude", true),
                new ReglaMarcadoEntidad("R-004", "idiota", "insulto", true)));

        servicio.marcar(evento(13L, "Idiota", "otra estafa"));

        ArgumentCaptor<CasoEntidad> caso = ArgumentCaptor.forClass(CasoEntidad.class);
        verify(casos).save(caso.capture());
        assertThat(caso.getValue().getEvidencias()).extracting(Evidencia::reglaId).containsExactly("R-004", "R-001");
    }

    private static PublicacionCreadaEvent evento(long id, String titulo, String cuerpo) {
        return new PublicacionCreadaEvent(id, "autor-1", titulo, cuerpo, "2026-12-06T10:00");
    }
}
