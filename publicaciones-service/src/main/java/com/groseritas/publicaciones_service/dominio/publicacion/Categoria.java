package com.groseritas.publicaciones_service.dominio.publicacion;

import java.util.Arrays;

public enum Categoria {
    ACADEMICO,
    EVENTOS,
    SERVICIOS,
    COMPRA_VENTA,
    GENERAL;

    public static Categoria desdeTexto(String valor) {
        if (valor == null || valor.isBlank()) {
            throw new CategoriaInexistenteException(valor);
        }
        return Arrays.stream(values())
                .filter(c -> c.name().equalsIgnoreCase(valor.strip()))
                .findFirst()
                .orElseThrow(() -> new CategoriaInexistenteException(valor));
    }
}