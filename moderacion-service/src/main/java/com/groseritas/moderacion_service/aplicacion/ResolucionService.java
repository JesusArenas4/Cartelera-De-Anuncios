package com.groseritas.moderacion_service.aplicacion;

import java.time.Clock;
import java.time.Instant;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.groseritas.moderacion_service.dominio.caso.CasoNoEncontradoException;
import com.groseritas.moderacion_service.dominio.caso.CasoYaResueltoException;
import com.groseritas.moderacion_service.dominio.resolucion.Decision;
import com.groseritas.moderacion_service.dominio.resolucion.Resolucion;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoRepositorio;
import com.groseritas.moderacion_service.infraestructura.persistencia.DecisionEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.RegistroDecisionRepositorio;
import com.groseritas.moderacion_service.messaging.PublicadorCasoResuelto;

@Service
public class ResolucionService {

    private final CasoRepositorio casos;
    private final RegistroDecisionRepositorio registro;
    private final PublicadorCasoResuelto eventos;
    private final RestriccionService restricciones;
    private final Clock reloj;

    public ResolucionService(CasoRepositorio casos, RegistroDecisionRepositorio registro,
            PublicadorCasoResuelto eventos, RestriccionService restricciones, Clock reloj) {
        this.casos = casos;
        this.registro = registro;
        this.eventos = eventos;
        this.restricciones = restricciones;
        this.reloj = reloj;
    }

    @Transactional
    public Resolucion resolver(Long casoId, Decision decision, String justificacion, String moderadorId) {
        return resolver(casoId, decision, justificacion, null, moderadorId);
    }

    @Transactional
    public Resolucion resolver(Long casoId, Decision decision, String justificacion, Instant fechaFin,
            String moderadorId) {
        CasoEntidad caso = casos.findById(casoId).orElseThrow(() -> new CasoNoEncontradoException(casoId));
        Resolucion resolucion = Resolucion.sobre(caso.getId(), caso.getEstado(), decision, moderadorId,
                justificacion, reloj.instant());

        if (decision == Decision.RESTRINGIR_AUTOR) {
            restricciones.restringir(caso.getAutorId(), resolucion.justificacion(), fechaFin);
        }

        caso.marcarResuelto();
        try {
            casos.saveAndFlush(caso);
        } catch (OptimisticLockingFailureException conflicto) {
            throw new CasoYaResueltoException(casoId);
        }

        registro.save(DecisionEntidad.de(resolucion, caso));
        eventos.casoResuelto(resolucion, caso.getPublicacionId(), caso.getAutorId());
        return resolucion;
    }
}