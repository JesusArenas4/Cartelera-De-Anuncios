package com.groseritas.moderacion_service.aplicacion;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.groseritas.moderacion_service.infraestructura.persistencia.ReglaMarcadoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.ReglaMarcadoRepositorio;

/**
 * Reglas de marcado con las que arranca el sistema (HU-14).
 *
 * Inserta solo las que faltan, por id: se puede ejecutar en cada arranque sin duplicar nada y sin
 * reactivar una regla que un moderador haya desactivado.
 */
@Component
public class ReglasIniciales implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ReglasIniciales.class);

    static final List<ReglaMarcadoEntidad> REGLAS = List.of(
            new ReglaMarcadoEntidad("R-001", "estafa", "fraude", true),
            new ReglaMarcadoEntidad("R-002", "dinero fácil", "fraude", true),
            new ReglaMarcadoEntidad("R-003", "consignación previa", "fraude", true),
            new ReglaMarcadoEntidad("R-004", "idiota", "insulto", true),
            new ReglaMarcadoEntidad("R-005", "imbécil", "insulto", true),
            new ReglaMarcadoEntidad("R-006", "estúpido", "insulto", true),
            new ReglaMarcadoEntidad("R-007", "haz clic aquí", "spam", true),
            new ReglaMarcadoEntidad("R-008", "oferta limitada", "spam", true));

    private final ReglaMarcadoRepositorio repositorio;

    public ReglasIniciales(ReglaMarcadoRepositorio repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        long nuevas = REGLAS.stream()
                .filter(regla -> !repositorio.existsById(regla.getId()))
                .map(repositorio::save)
                .count();
        if (nuevas > 0) {
            log.info("Reglas de marcado iniciales insertadas: {}", nuevas);
        }
    }
}
