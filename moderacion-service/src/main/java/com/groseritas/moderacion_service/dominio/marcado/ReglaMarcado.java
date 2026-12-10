package com.groseritas.moderacion_service.dominio.marcado;

/**
 * Regla de marcado: un término que, si aparece en un texto, genera una señal para revisión.
 *
 * La regla señala, no decide: una coincidencia nunca oculta ni sanciona nada. Solo pone la
 * publicación frente a un moderador humano, que es quien decide.
 *
 * Dominio puro: sin Spring ni JPA, para que la regla se pruebe con JUnit y nada más (RQ-02).
 *
 * @param id             identificador de la regla, se copia en cada coincidencia
 * @param termino        palabra o frase a buscar; no puede ser nulo ni vacío
 * @param categoriaSenal categoría con la que se etiqueta la señal (por ejemplo, fraude o insulto)
 * @param activa         si es falsa, el motor ignora la regla
 */
public record ReglaMarcado(String id, String termino, String categoriaSenal, boolean activa) {

    public ReglaMarcado {
        if (termino == null || termino.isBlank()) {
            throw new IllegalArgumentException("El término de la regla de marcado no puede ser nulo ni vacío");
        }
    }

    /**
     * Forma canónica de un término (HU-23): minúsculas, sin tildes (la ñ se conserva), sin espacios
     * en los extremos y con un solo espacio entre palabras. Es la que se guarda al agregar una regla
     * y con la que se comparan dos términos para saber si son el mismo: "Dinero  Fácil" y
     * "dinero facil" lo son.
     *
     * Usa la misma normalización que el motor, así que no cambia qué textos coinciden.
     */
    public static String normalizarTermino(String termino) {
        if (termino == null) {
            return "";
        }
        return MotorMarcado.normalizar(termino.strip()).replaceAll("\\s+", " ");
    }

    /** Si esta regla busca el mismo término que {@code otro}, una vez normalizados los dos. */
    public boolean tieneElTermino(String otro) {
        return normalizarTermino(termino).equals(normalizarTermino(otro));
    }
}
