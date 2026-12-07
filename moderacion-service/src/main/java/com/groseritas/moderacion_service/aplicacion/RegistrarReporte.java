package com.groseritas.moderacion_service.aplicacion;

import java.time.Clock;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.groseritas.moderacion_service.dominio.caso.EstadoCaso;
import com.groseritas.moderacion_service.dominio.caso.Reporte;
import com.groseritas.moderacion_service.event.PublicacionReportadaEvent;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoRepositorio;
import com.groseritas.moderacion_service.infraestructura.persistencia.EventoProcesadoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.EventoProcesadoRepositorio;

/**
 * Registra un reporte de autor (HU-07, RF-05): crea el caso pendiente de la publicación o, si ya
 * hay uno, le suma el reporte.
 *
 * Es idempotente por {@code eventId}: RabbitMQ entrega "al menos una vez", y el mismo evento
 * recibido dos veces no duplica el caso ni el reporte. El registro del evento y el caso se guardan
 * en la misma transacción.
 *
 * El caso solo señala; no oculta la publicación. Decide un moderador humano (HU-17).
 */
@Service
public class RegistrarReporte {

    static final String PREFIJO_CLAVE = "PublicacionReportada:";

    private final CasoRepositorio casos;
    private final EventoProcesadoRepositorio eventosProcesados;
    private final Clock reloj;

    public RegistrarReporte(CasoRepositorio casos, EventoProcesadoRepositorio eventosProcesados, Clock reloj) {
        this.casos = casos;
        this.eventosProcesados = eventosProcesados;
        this.reloj = reloj;
    }

    @Transactional
    public Resultado registrar(PublicacionReportadaEvent evento) {
        String clave = PREFIJO_CLAVE + evento.eventId();
        if (eventosProcesados.existsById(clave)) {
            return Resultado.DUPLICADO;
        }
        eventosProcesados.save(new EventoProcesadoEntidad(clave, reloj.instant()));

        Reporte reporte = new Reporte(evento.reportanteId(), evento.motivo(), evento.ocurridoEn());
        Optional<CasoEntidad> abierto = casos.findFirstByPublicacionIdAndEstadoOrderByCreadoEnAsc(
                evento.publicacionId(), EstadoCaso.PENDIENTE);
        if (abierto.isPresent()) {
            CasoEntidad caso = abierto.get();
            if (!caso.agregarReporte(reporte)) {
                return Resultado.REPORTANTE_REPETIDO;
            }
            casos.save(caso);
            return Resultado.REPORTE_AGREGADO;
        }
        casos.save(CasoEntidad.reportado(evento.publicacionId(), evento.autorPublicacionId(),
                evento.textoPublicacion(), reporte, reloj.instant()));
        return Resultado.CASO_CREADO;
    }

    public enum Resultado {
        CASO_CREADO,
        REPORTE_AGREGADO,
        /** Otro evento, pero la misma persona ya había reportado ese caso: no se cuenta de nuevo. */
        REPORTANTE_REPETIDO,
        /** El mismo evento (mismo eventId) ya se había procesado. */
        DUPLICADO
    }
}
