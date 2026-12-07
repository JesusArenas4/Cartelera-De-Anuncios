package com.groseritas.moderacion_service.aplicacion;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import com.groseritas.moderacion_service.aplicacion.RegistrarReporte.Resultado;
import com.groseritas.moderacion_service.dominio.caso.EstadoCaso;
import com.groseritas.moderacion_service.dominio.caso.Evidencia;
import com.groseritas.moderacion_service.event.PublicacionReportadaEvent;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoRepositorio;
import com.groseritas.moderacion_service.infraestructura.persistencia.EventoProcesadoRepositorio;
import com.groseritas.moderacion_service.seguridad.TokensDePrueba;

/** HU-07 sobre H2, sin broker: qué queda guardado según los eventos que llegan. */
@SpringBootTest
@ActiveProfiles("test")
@Import(TokensDePrueba.Decodificador.class)
class RegistrarReporteIntegracionTest {

    private static final Instant AHORA = Instant.parse("2026-12-07T15:00:00Z");

    @Autowired
    private RegistrarReporte registro;
    @Autowired
    private CasoRepositorio casos;
    @Autowired
    private EventoProcesadoRepositorio eventos;

    @BeforeEach
    void limpiar() {
        casos.deleteAll();
        // En lote: EventoProcesadoEntidad siempre se declara nueva y delete() la ignoraría.
        eventos.deleteAllInBatch();
    }

    @Test
    void elPrimerReporteAbreUnCasoPendienteConElTextoCopiadoYSinEvidencias() {
        Resultado resultado = registro.registrar(evento("e-1", 200L, "reportante-1", "Es spam"));

        assertThat(resultado).isEqualTo(Resultado.CASO_CREADO);
        assertThat(casos.findByPublicacionId(200L)).singleElement().satisfies(caso -> {
            assertThat(caso.getEstado()).isEqualTo(EstadoCaso.PENDIENTE);
            assertThat(caso.getAutorId()).isEqualTo("autor-1");
            assertThat(caso.getTexto()).isEqualTo("Título\nCuerpo");
            assertThat(caso.getEvidencias()).isEmpty();
            assertThat(caso.getReportes()).singleElement().satisfies(reporte -> {
                assertThat(reporte.reportanteId()).isEqualTo("reportante-1");
                assertThat(reporte.motivo()).isEqualTo("Es spam");
                assertThat(reporte.reportadoEn()).isEqualTo(AHORA);
            });
        });
    }

    @Test
    void elMismoEventoDosVecesDejaUnSoloCasoConUnSoloReporte() {
        PublicacionReportadaEvent evento = evento("e-2", 201L, "reportante-1", "Es spam");

        Resultado primero = registro.registrar(evento);
        Resultado segundo = registro.registrar(evento);

        assertThat(primero).isEqualTo(Resultado.CASO_CREADO);
        assertThat(segundo).isEqualTo(Resultado.DUPLICADO);
        assertThat(casos.findByPublicacionId(201L)).hasSize(1);
        assertThat(casos.findByPublicacionId(201L).get(0).getReportes()).hasSize(1);
        assertThat(eventos.count()).isEqualTo(1);
    }

    @Test
    void otroAutorQueReportaLaMismaPublicacionSeSumaAlMismoCaso() {
        registro.registrar(evento("e-3", 202L, "reportante-1", "Es spam"));

        Resultado resultado = registro.registrar(evento("e-4", 202L, "reportante-2", "Es una estafa"));

        assertThat(resultado).isEqualTo(Resultado.REPORTE_AGREGADO);
        assertThat(casos.findByPublicacionId(202L)).singleElement()
                .satisfies(caso -> assertThat(caso.getReportes()).hasSize(2));
    }

    @Test
    void elMismoAutorConOtroEventoNoCuentaDosVecesEnElCaso() {
        registro.registrar(evento("e-5", 203L, "reportante-1", "Es spam"));

        Resultado resultado = registro.registrar(evento("e-6", 203L, "reportante-1", "Sigue siendo spam"));

        assertThat(resultado).isEqualTo(Resultado.REPORTANTE_REPETIDO);
        assertThat(casos.findByPublicacionId(203L)).singleElement()
                .satisfies(caso -> assertThat(caso.getReportes()).hasSize(1));
    }

    @Test
    void unCasoYaMarcadoPorLasReglasRecibeElReporteYConservaSuEvidencia() {
        Evidencia evidencia = new Evidencia("R-001", "estafa", "fraude", 0, 6);
        casos.save(CasoEntidad.marcado(204L, "autor-1", "estafa total", List.of(evidencia), AHORA));

        Resultado resultado = registro.registrar(evento("e-7", 204L, "reportante-1", "Es spam"));

        assertThat(resultado).isEqualTo(Resultado.REPORTE_AGREGADO);
        assertThat(casos.findByPublicacionId(204L)).singleElement().satisfies(caso -> {
            assertThat(caso.getEvidencias()).containsExactly(evidencia);
            assertThat(caso.getReportes()).hasSize(1);
            assertThat(caso.getTexto()).isEqualTo("estafa total");
        });
    }

    @Test
    void publicacionesDistintasAbrenCasosDistintos() {
        registro.registrar(evento("e-8", 205L, "reportante-1", "Es spam"));
        registro.registrar(evento("e-9", 206L, "reportante-1", "Es spam"));

        assertThat(casos.findByPublicacionId(205L)).hasSize(1);
        assertThat(casos.findByPublicacionId(206L)).hasSize(1);
    }

    private static PublicacionReportadaEvent evento(String eventId, long publicacionId, String reportanteId,
            String motivo) {
        return new PublicacionReportadaEvent(eventId, 1, publicacionId, "Título\nCuerpo", "autor-1", motivo,
                reportanteId, AHORA);
    }
}
