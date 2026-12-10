package com.groseritas.moderacion_service.dto;

import com.groseritas.moderacion_service.dominio.marcado.ReglaMarcado;

/** Una regla de marcado tal como la ve el moderador (HU-23). */
public record ReglaResponse(String id, String termino, String categoriaSenal, boolean activa) {

    public static ReglaResponse desde(ReglaMarcado regla) {
        return new ReglaResponse(regla.id(), regla.termino(), regla.categoriaSenal(), regla.activa());
    }
}
