package com.groseritas.publicaciones_service.dominio.cartelera;

/** Cuántas publicaciones trae una página de la cartelera. */
public record TamanoPagina(int valor) {

    public static final int POR_DEFECTO = 20;
    public static final int MAXIMO = 50;

    public TamanoPagina {
        if (valor < 1 || valor > MAXIMO) {
            throw new FiltroInvalidoException("El tamaño de página debe estar entre 1 y " + MAXIMO);
        }
    }

    /** Sin parámetro, la página es de {@value #POR_DEFECTO}. */
    public static TamanoPagina de(Integer valor) {
        return new TamanoPagina(valor == null ? POR_DEFECTO : valor);
    }
}
