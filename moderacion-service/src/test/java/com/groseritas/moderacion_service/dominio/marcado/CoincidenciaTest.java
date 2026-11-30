package com.groseritas.moderacion_service.dominio.marcado;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CoincidenciaTest {

    @Test
    @DisplayName("Inicio y fin delimitan el fragmento con substring sobre el texto original")
    void delimitaElFragmentoOriginal() {
        String texto = "Esto es una ESTÁFA total";
        Coincidencia coincidencia = new Coincidencia("r-1", "estafa", "fraude", 12, 18);

        assertEquals("ESTÁFA", texto.substring(coincidencia.inicio(), coincidencia.fin()));
        assertEquals("r-1", coincidencia.reglaId());
        assertEquals("estafa", coincidencia.termino());
        assertEquals("fraude", coincidencia.categoriaSenal());
    }
}
