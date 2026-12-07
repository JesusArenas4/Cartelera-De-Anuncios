package com.groseritas.moderacion_service.aplicacion;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.groseritas.moderacion_service.dominio.caso.Caso;
import com.groseritas.moderacion_service.dominio.caso.CasoNoEncontradoException;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoRepositorio;

/**
 * La evidencia completa de un caso (HU-16): el texto copiado, los reportes con sus motivos y quién
 * los hizo, y los términos que marcaron las reglas con su posición.
 *
 * Lee solo de la base de moderación, como la cola: el moderador decide sobre el texto que se
 * reportó o se marcó, no sobre una versión editada después.
 */
@Service
public class DetalleCasoService {

    private final CasoRepositorio casos;

    public DetalleCasoService(CasoRepositorio casos) {
        this.casos = casos;
    }

    /** @throws CasoNoEncontradoException si no hay un caso con ese id */
    @Transactional(readOnly = true)
    public Caso detalle(Long id) {
        return casos.findById(id).map(CasoEntidad::aDominio).orElseThrow(() -> new CasoNoEncontradoException(id));
    }
}
