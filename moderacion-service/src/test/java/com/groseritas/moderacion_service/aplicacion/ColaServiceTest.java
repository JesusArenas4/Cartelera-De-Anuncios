package com.groseritas.moderacion_service.aplicacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

import com.groseritas.moderacion_service.aplicacion.ColaService.Cola;
import com.groseritas.moderacion_service.dominio.caso.EstadoCaso;
import com.groseritas.moderacion_service.dominio.caso.FiltroCasoInvalidoException;
import com.groseritas.moderacion_service.dominio.caso.Reporte;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoRepositorio;

@ExtendWith(MockitoExtension.class)
class ColaServiceTest {

    static final Instant AHORA = Instant.parse("2026-12-07T15:00:00Z");

    @Mock
    private CasoRepositorio casos;

    private ColaService servicio() {
        return new ColaService(casos);
    }

    @Test
    void pideSoloLosPendientesOrdenadosDelMasAntiguoAlMasReciente() {
        when(casos.findByEstado(eq(EstadoCaso.PENDIENTE), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        servicio().pendientes(null, null);

        ArgumentCaptor<Pageable> pagina = ArgumentCaptor.forClass(Pageable.class);
        verify(casos).findByEstado(eq(EstadoCaso.PENDIENTE), pagina.capture());
        assertThat(pagina.getValue().getPageNumber()).isZero();
        assertThat(pagina.getValue().getPageSize()).isEqualTo(20);
        assertThat(pagina.getValue().getSort())
                .containsExactly(Sort.Order.asc("creadoEn"), Sort.Order.asc("id"));
    }

    @Test
    void devuelveLosCasosEnElOrdenDeLaConsultaYElTotalDePendientes() {
        CasoEntidad viejo = entidad(1L, 100L, AHORA.minusSeconds(120));
        CasoEntidad nuevo = entidad(2L, 101L, AHORA);
        when(casos.findByEstado(eq(EstadoCaso.PENDIENTE), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(viejo, nuevo), PageRequest.of(0, 2), 5));

        Cola cola = servicio().pendientes(0, 2);

        assertThat(cola.casos()).extracting(c -> c.publicacionId()).containsExactly(100L, 101L);
        assertThat(cola.casos().get(0).cantidadReportes()).isEqualTo(1);
        assertThat(cola.totalPendientes()).isEqualTo(5);
        assertThat(cola.pagina()).isZero();
        assertThat(cola.tamano()).isEqualTo(2);
        assertThat(cola.hayMas()).isTrue();
    }

    @Test
    void enLaUltimaPaginaNoHayMas() {
        when(casos.findByEstado(eq(EstadoCaso.PENDIENTE), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(entidad(3L, 102L, AHORA)), PageRequest.of(2, 2), 5));

        Cola cola = servicio().pendientes(2, 2);

        assertThat(cola.hayMas()).isFalse();
    }

    @Test
    void unaPaginaInvalidaNoLlegaALaBase() {
        assertThatThrownBy(() -> servicio().pendientes(-1, 20)).isInstanceOf(FiltroCasoInvalidoException.class);
        assertThatThrownBy(() -> servicio().pendientes(0, 0)).isInstanceOf(FiltroCasoInvalidoException.class);
        assertThatThrownBy(() -> servicio().pendientes(0, 51)).isInstanceOf(FiltroCasoInvalidoException.class);
        verifyNoInteractions(casos);
    }

    private static CasoEntidad entidad(Long id, Long publicacionId, Instant creadoEn) {
        CasoEntidad caso = CasoEntidad.reportado(publicacionId, "autor-1", "Título\nCuerpo",
                new Reporte("reportante-1", "Es spam", creadoEn), creadoEn);
        ReflectionTestUtils.setField(caso, "id", id);
        return caso;
    }
}
