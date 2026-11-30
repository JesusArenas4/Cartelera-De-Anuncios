package com.groseritas.moderacion_service.dominio.marcado;

/**
 * Una aparición del término de una regla dentro de un texto.
 *
 * Las posiciones se refieren al texto original, tal como lo escribió el autor, y no a su
 * versión normalizada: así la interfaz del moderador puede resaltar el fragmento exacto con
 * {@code texto.substring(inicio, fin)}.
 *
 * @param reglaId        id de la regla que coincidió
 * @param termino        término de la regla
 * @param categoriaSenal categoría de la señal
 * @param inicio         índice del primer carácter, inclusivo
 * @param fin            índice siguiente al último carácter, exclusivo
 */
public record Coincidencia(String reglaId, String termino, String categoriaSenal, int inicio, int fin) {
}
