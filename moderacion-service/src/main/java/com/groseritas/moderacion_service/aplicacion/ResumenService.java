package com.groseritas.moderacion_service.aplicacion;

import java.time.Duration;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.groseritas.moderacion_service.dominio.caso.EstadoCaso;
import com.groseritas.moderacion_service.dto.ResumenResponse;
import com.groseritas.moderacion_service.dto.ResumenResponse.MotivoConteo;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoRepositorio;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoRepositorio.ConteoPorEstado;
import com.groseritas.moderacion_service.infraestructura.persistencia.RegistroDecisionRepositorio;
import com.groseritas.moderacion_service.infraestructura.persistencia.RegistroDecisionRepositorio.TiemposResolucion;

/**
 * Calcula el resumen de moderación con consultas agregadas sobre casos y el registro de decisiones
 * (HU-24, RF-13), sin contadores aparte. Sin datos responde ceros.
 */
@Service
public class ResumenService {

    private final CasoRepositorio casos;
    private final RegistroDecisionRepositorio registro;

    public ResumenService(CasoRepositorio casos, RegistroDecisionRepositorio registro) {
        this.casos = casos;
        this.registro = registro;
    }

    @Transactional(readOnly = true)
    public ResumenResponse obtenerResumen() {
        long pendientes = 0;
        long resueltos = 0;
        for (ConteoPorEstado fila : casos.contarPorEstado()) {
            if (fila.getEstado() == EstadoCaso.PENDIENTE) {
                pendientes = fila.getTotal();
            } else if (fila.getEstado() == EstadoCaso.RESUELTO) {
                resueltos = fila.getTotal();
            }
        }

        List<MotivoConteo> porMotivo = casos.contarPorMotivo().stream()
                .map(fila -> new MotivoConteo(fila.getMotivo(), fila.getTotal()))
                .toList();

        long totalDecisiones = registro.count();
        double promedioMinutos = calcularPromedioMinutos(registro.tiemposDeResolucion());

        return new ResumenResponse(
                pendientes + resueltos,
                pendientes,
                resueltos,
                totalDecisiones,
                promedioMinutos,
                porMotivo);
    }

    private double calcularPromedioMinutos(List<TiemposResolucion> tiempos) {
        if (tiempos.isEmpty()) {
            return 0.0;
        }
        double sumaMinutos = tiempos.stream()
                .mapToDouble(t -> Duration.between(t.getCreadoEn(), t.getResueltoEn()).toMillis() / 60_000.0)
                .sum();
        double promedio = sumaMinutos / tiempos.size();
        return Math.round(promedio * 100.0) / 100.0;
    }
}