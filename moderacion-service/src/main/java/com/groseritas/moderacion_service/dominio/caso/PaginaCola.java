package com.groseritas.moderacion_service.dominio.caso;

/**
 * Qué página de la cola se pide (HU-15): {@code numero} empieza en 0.
 *
 * Java puro, sin Spring (RQ-02): la capa de aplicación la traduce a la consulta.
 */
public record PaginaCola(int numero, int tamano) {

    public static final int TAMANO_POR_DEFECTO = 20;
    public static final int TAMANO_MAXIMO = 50;

    public PaginaCola {
        if (numero < 0) {
            throw new FiltroCasoInvalidoException("La página no puede ser negativa");
        }
        if (tamano < 1 || tamano > TAMANO_MAXIMO) {
            throw new FiltroCasoInvalidoException("El tamaño de página debe estar entre 1 y " + TAMANO_MAXIMO);
        }
    }

    /** Sin parámetros, la primera página de {@value #TAMANO_POR_DEFECTO} casos. */
    public static PaginaCola de(Integer numero, Integer tamano) {
        return new PaginaCola(numero == null ? 0 : numero, tamano == null ? TAMANO_POR_DEFECTO : tamano);
    }
}
