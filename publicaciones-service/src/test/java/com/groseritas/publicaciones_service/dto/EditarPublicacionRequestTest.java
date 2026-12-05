package com.groseritas.publicaciones_service.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class EditarPublicacionRequestTest {

    private static Validator validator;

    @BeforeAll
    static void iniciarValidador() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    @DisplayName("DTO válido no produce violaciones")
    void dtoValidoSinViolaciones() {
        var dto = new EditarPublicacionRequest("Título válido", "Cuerpo válido", "ACADEMICO");
        Set<ConstraintViolation<EditarPublicacionRequest>> errores = validator.validate(dto);
        assertThat(errores).isEmpty();
    }

    @Test
    @DisplayName("Título vacío o mayor a 150 caracteres falla validación")
    void tituloInvalidoFallaValidacion() {
        var vacio = new EditarPublicacionRequest("   ", "Cuerpo válido", "ACADEMICO");
        var largo = new EditarPublicacionRequest("a".repeat(151), "Cuerpo válido", "ACADEMICO");

        assertThat(validator.validate(vacio))
                .extracting(v -> v.getPropertyPath().toString())
                .containsExactly("titulo");
        assertThat(validator.validate(largo))
                .extracting(v -> v.getPropertyPath().toString())
                .containsExactly("titulo");
    }

    @Test
    @DisplayName("Cuerpo o categoría vacíos fallan validación")
    void cuerpoYCategoriaVaciosFallanValidacion() {
        var dto = new EditarPublicacionRequest("Título", "", " ");
        assertThat(validator.validate(dto))
                .extracting(v -> v.getPropertyPath().toString())
                .containsExactlyInAnyOrder("cuerpo", "categoria");
    }
}