package com.groseritas.moderacion_service.dominio.caso;

/** Un caso nace pendiente y sale de la cola cuando un moderador lo resuelve (HU-17). */
public enum EstadoCaso {
    PENDIENTE,
    RESUELTO
}
