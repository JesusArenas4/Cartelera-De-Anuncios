package com.groseritas.publicaciones_service.dto;

/**
 * Cuerpo opcional de DELETE /api/publicaciones/{id}: el porqué de un moderador que borra lo ajeno
 * (HU-22). El largo y que no esté vacía se validan en el dominio.
 */
public record JustificacionRequest(String justificacion) {}
