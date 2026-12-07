package com.groseritas.publicaciones_service.aplicacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.test.util.ReflectionTestUtils;

import com.groseritas.publicaciones_service.dominio.publicacion.Categoria;
import com.groseritas.publicaciones_service.dominio.publicacion.Publicacion;
import com.groseritas.publicaciones_service.dominio.publicacion.ReporteNoDisponibleException;
import com.groseritas.publicaciones_service.dominio.publicacion.ReporteSobrePropiaException;
import com.groseritas.publicaciones_service.dominio.publicacion.ReporteSobrePublicacionInexistenteException;
import com.groseritas.publicaciones_service.dto.ReporteResponse;
import com.groseritas.publicaciones_service.event.PublicacionReportadaEvent;
import com.groseritas.publicaciones_service.messaging.PublicacionEventPublisher;
import com.groseritas.publicaciones_service.repository.PublicacionRepository;

class ReportarPublicacionTest {

    private static final Instant AHORA = Instant.parse("2026-12-07T15:00:00Z");
    private static final UUID AUTOR = UUID.randomUUID();
    private static final UUID REPORTANTE = UUID.randomUUID();

    private final PublicacionRepository publicaciones = mock(PublicacionRepository.class);
    private final PublicacionEventPublisher eventos = mock(PublicacionEventPublisher.class);
    private final ReportarPublicacion servicio =
            new ReportarPublicacion(publicaciones, eventos, Clock.fixed(AHORA, ZoneOffset.UTC));

    private void existe(long id, UUID autor) {
        Publicacion publicacion = Publicacion.crear("Monitor en venta", "Poco uso", Categoria.COMPRA_VENTA, autor);
        ReflectionTestUtils.setField(publicacion, "id", id);
        when(publicaciones.findById(id)).thenReturn(Optional.of(publicacion));
    }

    @Test
    void unReporteValidoEmiteElEventoVersion1ConTodosSusCampos() {
        existe(7L, AUTOR);

        ReporteResponse respuesta = servicio.reportar(7L, REPORTANTE, " Es spam ");

        ArgumentCaptor<PublicacionReportadaEvent> captura = ArgumentCaptor.forClass(PublicacionReportadaEvent.class);
        verify(eventos).publicarEventoReporte(captura.capture());
        PublicacionReportadaEvent evento = captura.getValue();
        assertThat(evento.eventId()).isNotBlank();
        assertThat(UUID.fromString(evento.eventId())).isNotNull();
        assertThat(evento.version()).isEqualTo(PublicacionReportadaEvent.VERSION_ACTUAL).isEqualTo(1);
        assertThat(evento.publicacionId()).isEqualTo(7L);
        assertThat(evento.textoPublicacion()).isEqualTo("Monitor en venta\nPoco uso");
        assertThat(evento.autorPublicacionId()).isEqualTo(AUTOR.toString());
        assertThat(evento.motivo()).isEqualTo("Es spam");
        assertThat(evento.reportanteId()).isEqualTo(REPORTANTE.toString());
        assertThat(evento.ocurridoEn()).isEqualTo(AHORA);
        assertThat(respuesta).isEqualTo(ReporteResponse.recibido(7L));
    }

    @Test
    void dosReportesGeneranEventIdDistintos() {
        existe(7L, AUTOR);

        servicio.reportar(7L, REPORTANTE, "Es spam");
        servicio.reportar(7L, REPORTANTE, "Es spam");

        ArgumentCaptor<PublicacionReportadaEvent> captura = ArgumentCaptor.forClass(PublicacionReportadaEvent.class);
        verify(eventos, org.mockito.Mockito.times(2)).publicarEventoReporte(captura.capture());
        assertThat(captura.getAllValues().get(0).eventId()).isNotEqualTo(captura.getAllValues().get(1).eventId());
    }

    @Test
    void reportarLaPropiaPublicacionFallaYNoEmiteNada() {
        existe(7L, AUTOR);

        assertThatThrownBy(() -> servicio.reportar(7L, AUTOR, "Es spam"))
                .isInstanceOf(ReporteSobrePropiaException.class);
        verifyNoInteractions(eventos);
    }

    @Test
    void unaPublicacionQueNoExisteFallaYNoEmiteNada() {
        when(publicaciones.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.reportar(99L, REPORTANTE, "Es spam"))
                .isInstanceOf(ReporteSobrePublicacionInexistenteException.class)
                .hasMessageContaining("99");
        verifyNoInteractions(eventos);
    }

    @Test
    void siElBrokerNoResponderLaRespuestaEsUnaExcepcionDe503NoUnReporteSilencioso() {
        existe(7L, AUTOR);
        doThrow(new AmqpConnectException(new RuntimeException("sin conexión")))
                .when(eventos).publicarEventoReporte(any());

        assertThatThrownBy(() -> servicio.reportar(7L, REPORTANTE, "Es spam"))
                .isInstanceOf(ReporteNoDisponibleException.class);
    }
}
