package com.groseritas.moderacion_service.dto;

import java.time.Instant;
import java.util.List;

import com.groseritas.moderacion_service.aplicacion.RegistroDecisionesService.Entrada;
import com.groseritas.moderacion_service.aplicacion.RegistroDecisionesService.Registro;
import com.groseritas.moderacion_service.dominio.resolucion.Decision;

/** Respuesta de GET /api/decisiones (HU-20): una página del registro, de la más reciente a la más antigua. */
public record RegistroDecisionesResponse(
        List<DecisionResponse> elementos,
        int pagina,
        int tamano,
        long total,
        boolean hayMas) {

    public static RegistroDecisionesResponse desde(Registro registro) {
        return new RegistroDecisionesResponse(
                registro.entradas().stream().map(DecisionResponse::desde).toList(),
                registro.pagina(), registro.tamano(), registro.total(), registro.hayMas());
    }

    public record DecisionResponse(
            Long id,
            long casoId,
            Long publicacionId,
            String autorId,
            Decision decision,
            String moderadorId,
            String justificacion,
            Instant fecha) {

        static DecisionResponse desde(Entrada entrada) {
            var r = entrada.resolucion();
            return new DecisionResponse(entrada.id(), r.casoId(), entrada.publicacionId(), entrada.autorId(),
                    r.decision(), r.moderadorId(), r.justificacion(), r.fecha());
        }
    }
}
