package com.groseritas.moderacion_service.dominio.marcado;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Evalúa un texto contra las reglas de marcado y devuelve dónde coincide cada una.
 *
 * El motor señala, no decide: devuelve coincidencias para que un moderador las revise.
 * No oculta, no rechaza y no sanciona nada.
 *
 * Cómo compara:
 * <ul>
 *   <li>Sin distinguir mayúsculas ni tildes: "ESTAFA" y "estáfa" coinciden con "estafa".
 *       La ñ se conserva, porque en español es otra letra ("año" no es "ano").</li>
 *   <li>Solo palabras completas: "puta" no coincide dentro de "computadora".</li>
 *   <li>Términos de varias palabras: entre palabra y palabra acepta cualquier cantidad de
 *       espacios en blanco.</li>
 *   <li>Reporta todas las ocurrencias de cada regla activa e ignora las inactivas.</li>
 * </ul>
 *
 * La normalización es carácter por carácter, con un mapeo 1:1: el texto normalizado tiene la
 * misma longitud que el original, así que las posiciones encontradas sobre él valen tal cual
 * sobre el texto original.
 *
 * Sin estado y sin Spring (RQ-02): se puede crear con {@code new} en cualquier prueba.
 */
public final class MotorMarcado {

    /** Una letra, un dígito o un guion bajo pegado al término lo vuelve parte de otra palabra. */
    private static final String CARACTER_DE_PALABRA = "[\\p{L}\\p{N}_]";

    private static final Comparator<Coincidencia> POR_POSICION = Comparator
            .comparingInt(Coincidencia::inicio)
            .thenComparingInt(Coincidencia::fin)
            .thenComparing(Coincidencia::reglaId, Comparator.nullsFirst(Comparator.naturalOrder()));

    /**
     * @param texto  texto escrito por el autor; puede ser nulo
     * @param reglas reglas a aplicar; puede ser nula o vacía
     * @return lista inmutable de coincidencias ordenada por {@code inicio}; vacía si no hay nada que evaluar
     */
    public List<Coincidencia> evaluar(String texto, Collection<ReglaMarcado> reglas) {
        if (texto == null || texto.isBlank() || reglas == null || reglas.isEmpty()) {
            return List.of();
        }

        String textoNormalizado = normalizar(texto);
        List<Coincidencia> coincidencias = new ArrayList<>();

        for (ReglaMarcado regla : reglas) {
            if (regla == null || !regla.activa()) {
                continue;
            }
            Matcher matcher = patronDe(regla.termino()).matcher(textoNormalizado);
            while (matcher.find()) {
                coincidencias.add(new Coincidencia(
                        regla.id(), regla.termino(), regla.categoriaSenal(), matcher.start(), matcher.end()));
            }
        }

        coincidencias.sort(POR_POSICION);
        return List.copyOf(coincidencias);
    }

    /**
     * Patrón de palabra completa para el término: cada palabra literal, separadas por uno o más
     * espacios, y sin una letra o dígito pegado a ninguno de los dos extremos.
     */
    private static Pattern patronDe(String termino) {
        String[] palabras = normalizar(termino.strip()).split("\\s+");
        StringBuilder patron = new StringBuilder("(?<!").append(CARACTER_DE_PALABRA).append(')');
        for (int i = 0; i < palabras.length; i++) {
            if (i > 0) {
                patron.append("\\s+");
            }
            patron.append(Pattern.quote(palabras[i]));
        }
        patron.append("(?!").append(CARACTER_DE_PALABRA).append(')');
        return Pattern.compile(patron.toString());
    }

    /** Minúsculas y sin tildes, sin cambiar la longitud del texto. */
    static String normalizar(String texto) {
        char[] caracteres = new char[texto.length()];
        for (int i = 0; i < caracteres.length; i++) {
            caracteres[i] = normalizar(texto.charAt(i));
        }
        return new String(caracteres);
    }

    /**
     * Mapeo 1:1 de un carácter. Pasa a minúscula y, si es una letra con marca diacrítica
     * (á, é, í, ó, ú, ü, à, ç...), devuelve su letra base. La ñ se deja igual.
     */
    static char normalizar(char caracter) {
        char minuscula = Character.toLowerCase(caracter);
        if (minuscula == 'ñ' || minuscula < 0x80) {
            return minuscula;
        }
        String descompuesto = Normalizer.normalize(String.valueOf(minuscula), Normalizer.Form.NFD);
        char base = descompuesto.charAt(0);
        return Character.isLetter(base) ? base : minuscula;
    }
}
