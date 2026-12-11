package com.groseritas.publicaciones_service.event;

/**
 * Evento CasoResuelto, contrato versión 1 (HU-17): lo emite moderacion-service cuando un moderador
 * resuelve un caso. Aquí se leen solo los campos que hacen falta para ocultar (HU-18); el autor, el
 * moderador y la fecha también viajan, pero este servicio no los usa.
 *
 * {@code decision} queda como texto: moderación puede agregar decisiones que a este servicio no le
 * toca atender, y no por eso el evento está mal.
 */
public record CasoResueltoEvent(String eventId, int version, Long publicacionId, String decision) {

    public static final int VERSION_SOPORTADA = 1;
    public static final String OCULTAR_PUBLICACION = "OCULTAR_PUBLICACION";

    public boolean pideOcultar() {
        return OCULTAR_PUBLICACION.equals(decision);
    }
}
