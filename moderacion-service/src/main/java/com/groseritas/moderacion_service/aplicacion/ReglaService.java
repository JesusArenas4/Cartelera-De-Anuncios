package com.groseritas.moderacion_service.aplicacion;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Supplier;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.groseritas.moderacion_service.dominio.marcado.ReglaDuplicadaException;
import com.groseritas.moderacion_service.dominio.marcado.ReglaMarcado;
import com.groseritas.moderacion_service.dominio.marcado.ReglaNoEncontradaException;
import com.groseritas.moderacion_service.infraestructura.persistencia.ReglaMarcadoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.ReglaMarcadoRepositorio;

/**
 * Administración de las reglas de marcado (HU-23, RF-11): el moderador las consulta, agrega y
 * desactiva para ajustar qué se marca.
 *
 * Desactivar no borra la regla ni toca los casos ya creados: su evidencia es una copia inmutable
 * del término (HU-14). Una regla desactivada solo deja de aplicarse a las publicaciones nuevas.
 */
@Service
public class ReglaService {

    private final ReglaMarcadoRepositorio reglas;
    private final Supplier<String> generadorId;

    @Autowired
    public ReglaService(ReglaMarcadoRepositorio reglas) {
        this(reglas, ReglaService::nuevoId);
    }

    ReglaService(ReglaMarcadoRepositorio reglas, Supplier<String> generadorId) {
        this.reglas = reglas;
        this.generadorId = generadorId;
    }

    /** Todas las reglas, activas e inactivas, ordenadas por id. */
    @Transactional(readOnly = true)
    public List<ReglaMarcado> listar() {
        return reglas.findAllByOrderByIdAsc().stream().map(ReglaMarcadoEntidad::aDominio).toList();
    }

    /**
     * Agrega una regla activa con el término normalizado (minúsculas, sin tildes y un solo espacio
     * entre palabras) y la categoría en minúsculas.
     *
     * Solo cuenta como duplicada si ya hay una regla <em>activa</em> con el mismo término: un término
     * desactivado se puede volver a agregar, y queda como una regla nueva.
     *
     * @throws ReglaDuplicadaException si ya hay una regla activa con ese término
     * @throws IllegalArgumentException si el término queda vacío
     */
    @Transactional
    public ReglaMarcado agregar(String termino, String categoriaSenal) {
        String normalizado = ReglaMarcado.normalizarTermino(termino);
        boolean duplicada = reglas.findByActivaTrue().stream()
                .map(ReglaMarcadoEntidad::aDominio)
                .anyMatch(regla -> regla.tieneElTermino(normalizado));
        if (duplicada) {
            throw new ReglaDuplicadaException(normalizado);
        }
        ReglaMarcado nueva = new ReglaMarcado(generadorId.get(), normalizado,
                categoriaSenal.strip().toLowerCase(Locale.ROOT), true);
        reglas.save(new ReglaMarcadoEntidad(nueva.id(), nueva.termino(), nueva.categoriaSenal(), true));
        return nueva;
    }

    /**
     * Desactiva la regla. Si ya estaba desactivada no pasa nada: se puede repetir sin error.
     *
     * @throws ReglaNoEncontradaException si no hay una regla con ese id
     */
    @Transactional
    public ReglaMarcado desactivar(String id) {
        ReglaMarcadoEntidad regla = reglas.findById(id).orElseThrow(() -> new ReglaNoEncontradaException(id));
        regla.desactivar();
        return regla.aDominio();
    }

    /**
     * Id corto y único para una regla agregada por un moderador, por ejemplo "R-3F9A1C07". Las
     * iniciales del sistema son R-001 a R-008; un número consecutivo chocaría si dos moderadores
     * agregan a la vez.
     */
    static String nuevoId() {
        return "R-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
    }
}
