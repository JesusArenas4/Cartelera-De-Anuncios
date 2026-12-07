package com.groseritas.moderacion_service.aplicacion;

import java.time.Clock;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.groseritas.moderacion_service.dominio.caso.Evidencia;
import com.groseritas.moderacion_service.dominio.marcado.Coincidencia;
import com.groseritas.moderacion_service.dominio.marcado.MotorMarcado;
import com.groseritas.moderacion_service.dominio.marcado.ReglaMarcado;
import com.groseritas.moderacion_service.event.PublicacionCreadaEvent;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoRepositorio;
import com.groseritas.moderacion_service.infraestructura.persistencia.EventoProcesadoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.EventoProcesadoRepositorio;
import com.groseritas.moderacion_service.infraestructura.persistencia.ReglaMarcadoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.ReglaMarcadoRepositorio;

/**
 * Marcado automático (HU-14, RF-06): evalúa una publicación recién creada con las reglas activas
 * y, si alguna coincide, abre un caso pendiente con la evidencia.
 *
 * Señala, no sanciona: no toca la publicación, que sigue visible en la cartelera. Un moderador
 * humano es quien decide.
 */
@Service
public class MarcadoService {

    static final String PREFIJO_CLAVE = "PublicacionCreada:";

    private final MotorMarcado motor = new MotorMarcado();
    private final ReglaMarcadoRepositorio reglas;
    private final CasoRepositorio casos;
    private final EventoProcesadoRepositorio eventosProcesados;
    private final Clock reloj;

    public MarcadoService(ReglaMarcadoRepositorio reglas, CasoRepositorio casos,
            EventoProcesadoRepositorio eventosProcesados, Clock reloj) {
        this.reglas = reglas;
        this.casos = casos;
        this.eventosProcesados = eventosProcesados;
        this.reloj = reloj;
    }

    /**
     * Procesa el evento una sola vez: si ya se procesó, no hace nada. El registro del evento y el
     * caso se guardan en la misma transacción, así que no queda uno sin el otro.
     */
    @Transactional
    public Resultado marcar(PublicacionCreadaEvent evento) {
        String clave = PREFIJO_CLAVE + evento.publicacionId();
        if (eventosProcesados.existsById(clave)) {
            return Resultado.DUPLICADO;
        }
        eventosProcesados.save(new EventoProcesadoEntidad(clave, reloj.instant()));

        List<ReglaMarcado> activas = reglas.findByActivaTrue().stream()
                .map(ReglaMarcadoEntidad::aDominio)
                .toList();
        String texto = evento.textoEvaluado();
        List<Coincidencia> coincidencias = motor.evaluar(texto, activas);
        if (coincidencias.isEmpty()) {
            return Resultado.SIN_COINCIDENCIAS;
        }

        List<Evidencia> evidencias = coincidencias.stream().map(Evidencia::de).toList();
        casos.save(CasoEntidad.marcado(evento.publicacionId(), evento.autorId(), texto, evidencias,
                reloj.instant()));
        return Resultado.CASO_CREADO;
    }

    public enum Resultado {
        CASO_CREADO,
        SIN_COINCIDENCIAS,
        DUPLICADO
    }
}
