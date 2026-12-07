package com.groseritas.moderacion_service.aplicacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.groseritas.moderacion_service.dominio.caso.Caso;
import com.groseritas.moderacion_service.dominio.caso.CasoNoEncontradoException;
import com.groseritas.moderacion_service.dominio.caso.EstadoCaso;
import com.groseritas.moderacion_service.dominio.caso.Evidencia;
import com.groseritas.moderacion_service.dominio.caso.Reporte;
import com.groseritas.moderacion_service.dominio.error.ErrorDominio;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoRepositorio;

@ExtendWith(MockitoExtension.class)
class DetalleCasoServiceTest {

    static final Instant AHORA = Instant.parse("2026-12-07T15:00:00Z");

    @Mock
    private CasoRepositorio casos;

    private DetalleCasoService servicio() {
        return new DetalleCasoService(casos);
    }

    @Test
    void devuelveElTextoLosReportesConQuienReportoYLaEvidencia() {
        CasoEntidad entidad = CasoEntidad.marcado(100L, "autor-1", "Gana dinero\nEstafa segura",
                List.of(new Evidencia("R-1", "estafa", "fraude", 12, 18)), AHORA);
        entidad.agregarReporte(new Reporte("reportante-1", "Es una estafa", AHORA.plusSeconds(5)));
        entidad.agregarReporte(new Reporte("reportante-2", "Pide dinero", AHORA.plusSeconds(9)));
        ReflectionTestUtils.setField(entidad, "id", 7L);
        when(casos.findById(7L)).thenReturn(Optional.of(entidad));

        Caso caso = servicio().detalle(7L);

        assertThat(caso.id()).isEqualTo(7L);
        assertThat(caso.texto()).isEqualTo("Gana dinero\nEstafa segura");
        assertThat(caso.estado()).isEqualTo(EstadoCaso.PENDIENTE);
        assertThat(caso.reportes()).extracting(Reporte::reportanteId, Reporte::motivo)
                .containsExactly(
                        tuple("reportante-1", "Es una estafa"),
                        tuple("reportante-2", "Pide dinero"));
        assertThat(caso.evidencias()).singleElement()
                .satisfies(e -> {
                    assertThat(e.termino()).isEqualTo("estafa");
                    assertThat(caso.texto().substring(e.inicio(), e.fin())).isEqualToIgnoringCase("estafa");
                });
    }

    @Test
    void unCasoInexistenteLanzaCasoNoEncontradoComoNoEncontrado() {
        when(casos.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio().detalle(99L))
                .isInstanceOf(CasoNoEncontradoException.class)
                .hasMessage("No existe el caso 99")
                .extracting(e -> ((ErrorDominio) e).tipo())
                .isEqualTo(ErrorDominio.Tipo.NO_ENCONTRADO);
    }
}
