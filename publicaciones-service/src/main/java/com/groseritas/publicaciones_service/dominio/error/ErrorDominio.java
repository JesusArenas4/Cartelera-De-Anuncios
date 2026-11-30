package com.groseritas.publicaciones_service.dominio.error;

/**
 * Base de las excepciones propias de cada historia. No conoce HTTP ni Spring: la capa api
 * traduce su tipo a un código de respuesta, así que una excepción nueva no obliga a tocar
 * el manejador global.
 */
public abstract class ErrorDominio extends RuntimeException {

    public enum Tipo { DATO_INVALIDO, PROHIBIDO, NO_ENCONTRADO, CONFLICTO, NO_DISPONIBLE }

    private final Tipo tipo;

    protected ErrorDominio(Tipo tipo, String mensaje) {
        this(tipo, mensaje, null);
    }

    protected ErrorDominio(Tipo tipo, String mensaje, Throwable causa) {
        super(mensaje, causa);
        this.tipo = tipo;
    }

    public Tipo tipo() {
        return tipo;
    }
}
