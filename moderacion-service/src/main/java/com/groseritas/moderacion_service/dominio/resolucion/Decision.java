package com.groseritas.moderacion_service.dominio.resolucion;

/**
 * Lo que un moderador decide al resolver un caso (RF-08).
 *
 * HU-17 define la base con {@link #SIN_ACCION}; HU-18 agrega ocultar la publicación y HU-19
 * restringir al autor, reutilizando la misma resolución y el mismo registro.
 */
public enum Decision {
    /** El caso se cierra sin sanción; la justificación deja constancia de por qué. */
    SIN_ACCION
}
