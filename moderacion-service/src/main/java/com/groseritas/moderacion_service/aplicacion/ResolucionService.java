package com.groseritas.moderacion_service.aplicacion;

import java.time.Clock;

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

/**
 * Resolver un caso (HU-17, RF-08): valida la decisión con el dominio, saca el caso de la cola,
 * deja la decisión en el registro (RF-10) y avisa con CasoResuelto.
 *
 * Todo en una transacción: o queda el caso resuelto con su fila en el registro, o no queda nada.
 * HU-18 y HU-19 agregan sus decisiones sobre este mismo flujo.
 */
@Service
public class ResolucionService {

    private final CasoRepositorio casos;
    private final RegistroDecisionRepositorio registro;
    private final PublicadorCasoResuelto eventos;
    private final Clock reloj;

    public ResolucionService(CasoRepositorio casos, RegistroDecisionRepositorio registro,
            PublicadorCasoResuelto eventos, Clock reloj) {
        this.casos = casos;
        this.registro = registro;
        this.eventos = eventos;
        this.reloj = reloj;
    }

    /**
     * @param moderadorId el {@code sub} del token; nunca un dato del cuerpo de la petición
     * @throws CasoNoEncontradoException                                                      404
     * @throws com.groseritas.moderacion_service.dominio.resolucion.JustificacionVaciaException 400
     * @throws CasoYaResueltoException 409, también cuando otro moderador lo resolvió a la vez
     */
    @Transactional
    public Resolucion resolver(Long casoId, Decision decision, String justificacion, String moderadorId) {
        CasoEntidad caso = casos.findById(casoId).orElseThrow(() -> new CasoNoEncontradoException(casoId));
        Resolucion resolucion = Resolucion.sobre(caso.getId(), caso.getEstado(), decision, moderadorId,
                justificacion, reloj.instant());

        caso.marcarResuelto();
        try {
            // El flush emite el UPDATE con la versión leída: si otro moderador ya resolvió el
            // caso, no actualiza ninguna fila y Hibernate lo reporta como conflicto.
            casos.saveAndFlush(caso);
        } catch (OptimisticLockingFailureException conflicto) {
            throw new CasoYaResueltoException(casoId);
        }

        registro.save(DecisionEntidad.de(resolucion, caso));
        eventos.casoResuelto(resolucion, caso.getPublicacionId(), caso.getAutorId());
        return resolucion;
    }
}
