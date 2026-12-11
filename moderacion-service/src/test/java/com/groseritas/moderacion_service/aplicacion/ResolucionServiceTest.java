package com.groseritas.moderacion_service.aplicacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.util.ReflectionTestUtils;

import com.groseritas.moderacion_service.dominio.caso.CasoNoEncontradoException;
import com.groseritas.moderacion_service.dominio.caso.CasoYaResueltoException;
import com.groseritas.moderacion_service.dominio.caso.EstadoCaso;
import com.groseritas.moderacion_service.dominio.caso.Evidencia;
import com.groseritas.moderacion_service.dominio.resolucion.Decision;
import com.groseritas.moderacion_service.dominio.resolucion.JustificacionVaciaException;
import com.groseritas.moderacion_service.dominio.resolucion.Resolucion;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoRepositorio;
import com.groseritas.moderacion_service.infraestructura.persistencia.DecisionEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.RegistroDecisionRepositorio;
import com.groseritas.moderacion_service.messaging.PublicadorCasoResuelto;

@ExtendWith(MockitoExtension.class)
class ResolucionServiceTest {

    static final Instant AHORA = Instant.parse("2026-12-10T15:00:00Z");

    @Mock
    private CasoRepositorio casos;
    @Mock
    private RegistroDecisionRepositorio registro;
    @Mock
    private PublicadorCasoResuelto eventos;

    private ResolucionService servicio;

    @BeforeEach
    void preparar() {
        servicio = new ResolucionService(casos, registro, eventos,mock(RestriccionService.class), Clock.fixed(AHORA, ZoneOffset.UTC));
    }

    @Test
    void resolverSinAccionSacaElCasoDeLaColaLoRegistraYAvisa() {
        CasoEntidad caso = casoPendiente(7L);
        when(casos.findById(7L)).thenReturn(Optional.of(caso));

        Resolucion resolucion = servicio.resolver(7L, Decision.SIN_ACCION, " Uso literal del término ", "mod-1");

        assertThat(resolucion).isEqualTo(
                new Resolucion(7L, Decision.SIN_ACCION, "mod-1", "Uso literal del término", AHORA));
        assertThat(caso.getEstado()).isEqualTo(EstadoCaso.RESUELTO);
        verify(casos).saveAndFlush(caso);

        ArgumentCaptor<DecisionEntidad> fila = ArgumentCaptor.forClass(DecisionEntidad.class);
        verify(registro).save(fila.capture());
        assertThat(fila.getValue().aDominio()).isEqualTo(resolucion);
        assertThat(fila.getValue().getPublicacionId()).isEqualTo(100L);
        assertThat(fila.getValue().getAutorId()).isEqualTo("autor-1");

        verify(eventos).casoResuelto(resolucion, 100L, "autor-1");
    }

    @Test
    void unCasoInexistenteResponde404SinRegistrarNada() {
        when(casos.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.resolver(99L, Decision.SIN_ACCION, "Motivo", "mod-1"))
                .isInstanceOf(CasoNoEncontradoException.class);
        verifyNoInteractions(registro, eventos);
    }

    @Test
    void sinJustificacionNoTocaElCaso() {
        CasoEntidad caso = casoPendiente(7L);
        when(casos.findById(7L)).thenReturn(Optional.of(caso));

        assertThatThrownBy(() -> servicio.resolver(7L, Decision.SIN_ACCION, "  ", "mod-1"))
                .isInstanceOf(JustificacionVaciaException.class);
        assertThat(caso.getEstado()).isEqualTo(EstadoCaso.PENDIENTE);
        verify(casos, never()).saveAndFlush(any());
        verifyNoInteractions(registro, eventos);
    }

    @Test
    void unCasoYaResueltoResponde409() {
        CasoEntidad caso = casoPendiente(7L);
        caso.marcarResuelto();
        when(casos.findById(7L)).thenReturn(Optional.of(caso));

        assertThatThrownBy(() -> servicio.resolver(7L, Decision.SIN_ACCION, "Otra opinión", "mod-2"))
                .isInstanceOf(CasoYaResueltoException.class);
        verifyNoInteractions(registro, eventos);
    }

    @Test
    void siOtroModeradorGanaLaCarreraElBloqueoOptimistaResponde409() {
        CasoEntidad caso = casoPendiente(7L);
        when(casos.findById(7L)).thenReturn(Optional.of(caso));
        when(casos.saveAndFlush(caso)).thenThrow(new ObjectOptimisticLockingFailureException(CasoEntidad.class, 7L));

        assertThatThrownBy(() -> servicio.resolver(7L, Decision.SIN_ACCION, "Motivo", "mod-2"))
                .isInstanceOf(CasoYaResueltoException.class);
        verifyNoInteractions(registro);
        verify(eventos, never()).casoResuelto(any(), anyLong(), anyString());
    }

    static CasoEntidad casoPendiente(long id) {
        CasoEntidad caso = CasoEntidad.marcado(100L, "autor-1", "Es una estafa",
                List.of(new Evidencia("R-001", "estafa", "fraude", 7, 13)), AHORA.minusSeconds(3600));
        ReflectionTestUtils.setField(caso, "id", id);
        return caso;
    }
}
