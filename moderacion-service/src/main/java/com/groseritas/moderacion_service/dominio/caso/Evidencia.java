package com.groseritas.moderacion_service.dominio.caso;

import com.groseritas.moderacion_service.dominio.marcado.Coincidencia;

/**
 * Por qué una regla señaló un caso: copia inmutable de la coincidencia en el momento de evaluar.
 *
 * Se copia el término y la categoría en lugar de guardar solo el id de la regla: si la regla se
 * edita o se desactiva después, la evidencia sigue diciendo lo que vio el motor (RF-06).
 *
 * Java puro, sin Spring ni JPA (RQ-02).
 *
 * @param reglaId        regla que coincidió
 * @param termino        término de la regla tal como estaba al evaluar
 * @param categoriaSenal categoría de la señal (fraude, insulto, spam...)
 * @param inicio         posición inicial en el texto evaluado, incluida
 * @param fin            posición final en el texto evaluado, excluida
 */
public record Evidencia(String reglaId, String termino, String categoriaSenal, int inicio, int fin) {

    public Evidencia {
        if (reglaId == null || reglaId.isBlank()) {
            throw new IllegalArgumentException("La evidencia necesita la regla que coincidió");
        }
        if (termino == null || termino.isBlank()) {
            throw new IllegalArgumentException("La evidencia necesita el término");
        }
        if (inicio < 0 || fin <= inicio) {
            throw new IllegalArgumentException("Posición inválida: [" + inicio + ", " + fin + ")");
        }
    }

    public static Evidencia de(Coincidencia coincidencia) {
        return new Evidencia(coincidencia.reglaId(), coincidencia.termino(), coincidencia.categoriaSenal(),
                coincidencia.inicio(), coincidencia.fin());
    }
}
