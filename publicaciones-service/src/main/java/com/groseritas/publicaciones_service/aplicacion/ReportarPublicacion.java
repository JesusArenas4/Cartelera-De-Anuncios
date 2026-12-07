package com.groseritas.publicaciones_service.aplicacion;

import java.time.Clock;
import java.util.UUID;

import org.springframework.amqp.AmqpException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.groseritas.publicaciones_service.dominio.publicacion.Publicacion;
import com.groseritas.publicaciones_service.dominio.publicacion.Reporte;
import com.groseritas.publicaciones_service.dominio.publicacion.ReporteNoDisponibleException;
import com.groseritas.publicaciones_service.dominio.publicacion.ReporteSobrePublicacionInexistenteException;
import com.groseritas.publicaciones_service.dto.ReporteResponse;
import com.groseritas.publicaciones_service.event.PublicacionReportadaEvent;
import com.groseritas.publicaciones_service.messaging.PublicacionEventPublisher;
import com.groseritas.publicaciones_service.repository.PublicacionRepository;

/**
 * Reportar una publicación ajena (HU-07, RF-05): valida el reporte y emite PublicacionReportada.
 *
 * Este servicio no guarda el reporte: lo recibe moderacion-service, que abre o actualiza el caso.
 * Por eso, si el evento no sale, el reporte falla con 503 en lugar de perderse en silencio.
 */
@Service
public class ReportarPublicacion {

    private final PublicacionRepository publicaciones;
    private final PublicacionEventPublisher eventos;
    private final Clock reloj;

    @Autowired
    public ReportarPublicacion(PublicacionRepository publicaciones, PublicacionEventPublisher eventos) {
        this(publicaciones, eventos, Clock.systemUTC());
    }

    ReportarPublicacion(PublicacionRepository publicaciones, PublicacionEventPublisher eventos, Clock reloj) {
        this.publicaciones = publicaciones;
        this.eventos = eventos;
        this.reloj = reloj;
    }

    public ReporteResponse reportar(Long publicacionId, UUID reportanteId, String motivo) {
        Publicacion publicacion = publicaciones.findById(publicacionId)
                .orElseThrow(() -> new ReporteSobrePublicacionInexistenteException(publicacionId));
        Reporte reporte = Reporte.de(publicacion, reportanteId, motivo);

        PublicacionReportadaEvent evento = PublicacionReportadaEvent.nuevo(
                reporte.publicacionId(),
                reporte.textoPublicacion(),
                reporte.autorPublicacionId(),
                reporte.motivo(),
                reporte.reportanteId().toString(),
                reloj.instant());
        try {
            eventos.publicarEventoReporte(evento);
        } catch (AmqpException e) {
            throw new ReporteNoDisponibleException(e);
        }
        return ReporteResponse.recibido(reporte.publicacionId());
    }
}
