package com.groseritas.moderacion_service.dominio.resolucion;

/**
 * Qué página del registro de decisiones se pide (HU-20): {@code numero} empieza en 0.
 *
 * Java puro, sin Spring (RQ-02): la capa de aplicación la traduce a la consulta.
 */
public record PaginaRegistro(int numero, int tamano) {

    public static final int TAMANO_POR_DEFECTO = 20;
    public static final int TAMANO_MAXIMO = 50;

    public PaginaRegistro {
        if (numero < 0) {
            throw new ParametroPaginaInvalidoException("La página no puede ser negativa");
        }
        if (tamano < 1 || tamano > TAMANO_MAXIMO) {
            throw new ParametroPaginaInvalidoException("El tamaño de página debe estar entre 1 y " + TAMANO_MAXIMO);
        }
    }

    /** Sin parámetros, la primera página de {@value #TAMANO_POR_DEFECTO} decisiones. */
    public static PaginaRegistro de(Integer numero, Integer tamano) {
        return new PaginaRegistro(numero == null ? 0 : numero, tamano == null ? TAMANO_POR_DEFECTO : tamano);
    }
}
