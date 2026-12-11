package com.groseritas.publicaciones_service.dominio.publicacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockMultipartFile;

/** Reglas de las imágenes de una publicación (HU-10): cuántas, con qué clave y de qué formato. */
class ImagenesPublicacionTest {

    private final ValidadorImagen validador = new ValidadorImagen(ValidadorImagen.TAMANO_MAXIMO_DEFECTO);

    private static Publicacion conImagenes(List<String> claves) {
        return Publicacion.crear("Título", "Cuerpo", Categoria.GENERAL, UUID.randomUUID(), claves);
    }

    @ParameterizedTest(name = "una publicación acepta {0} imágenes y conserva su orden")
    @ValueSource(ints = {1, 2, 3})
    void aceptaHastaTresImagenes(int cantidad) {
        List<String> claves = List.of("a.jpg", "b.jpg", "c.jpg").subList(0, cantidad);

        assertThat(conImagenes(claves).getClavesImagenes()).containsExactlyElementsOf(claves);
    }

    @Test
    @DisplayName("Una publicación con cuatro imágenes se rechaza")
    void rechazaLaCuartaImagen() {
        List<String> cuatro = Collections.nCopies(4, "a.jpg");

        assertThatThrownBy(() -> conImagenes(cuatro)).isInstanceOf(LimiteImagenesException.class);
    }

    @ParameterizedTest(name = "una publicación con imágenes [{0}] queda sin imágenes")
    @NullAndEmptySource
    void sinImagenesEsValida(List<String> claves) {
        assertThat(conImagenes(claves).getClavesImagenes()).isEmpty();
    }

    @ParameterizedTest(name = "la clave de imagen [{0}] no es válida")
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void rechazaUnaClaveVacia(String clave) {
        List<String> claves = Arrays.asList("a.jpg", clave);

        assertThatThrownBy(() -> conImagenes(claves)).isInstanceOf(ImagenInvalidaException.class);
    }

    @Test
    @DisplayName("Las claves se guardan sin espacios alrededor y no se pueden modificar desde afuera")
    void lasClavesQuedanLimpiasEInmutables() {
        List<String> claves = conImagenes(List.of("  a.jpg ")).getClavesImagenes();

        assertThat(claves).containsExactly("a.jpg");
        assertThatThrownBy(() -> claves.add("b.jpg")).isInstanceOf(UnsupportedOperationException.class);
    }

    @ParameterizedTest(name = "los bytes [{0}] son una imagen {1}")
    @CsvSource(textBlock = """
            FFD8FFE00010,             JPEG
            89504E470D0A1A0A00,       PNG
            474946383761,             GIF
            474946383961,             GIF
            524946462400000057454250, WEBP
            """)
    void reconoceElFormatoPorSuContenido(String hex, ValidadorImagen.TipoImagen esperado) throws IOException {
        assertThat(validador.detectarTipoReal(bytes(hex))).isEqualTo(esperado);
    }

    /** Cada fila es la cabecera de un formato válido con un byte cambiado o incompleta. */
    @ParameterizedTest(name = "los bytes [{0}] no son una imagen: {1}")
    @CsvSource(textBlock = """
            FFD8,                     JPEG incompleto
            00D8FF,                   JPEG con el primer byte alterado
            FF00FF,                   JPEG con el segundo byte alterado
            FFD800,                   JPEG con el tercer byte alterado
            89504E470D0A1A,           PNG incompleto
            89514E470D0A1A0A,         PNG con la P alterada
            89504E470D0A1A0B,         PNG con el último byte alterado
            4749463837,               GIF incompleto
            474946383561,             GIF de una versión que no existe
            474946383962,             GIF con el último byte alterado
            5249464624000000574542,   WEBP incompleto
            524946462400000057415645, RIFF que es audio WAVE y no WEBP
            """)
    void rechazaUnaCabeceraAlterada(String hex, String caso) {
        assertThatThrownBy(() -> validador.detectarTipoReal(bytes(hex)))
                .as("No debía aceptarse: %s", caso)
                .isInstanceOf(ImagenInvalidaException.class)
                .hasMessageContaining("Formato de imagen no válido");
    }

    @ParameterizedTest(name = "el formato {0} se guarda como {1} con extensión {2}")
    @CsvSource({"JPEG, image/jpeg, jpg", "PNG, image/png, png", "WEBP, image/webp, webp", "GIF, image/gif, gif"})
    void cadaFormatoTieneSuTipoYSuExtension(ValidadorImagen.TipoImagen tipo, String contentType, String extension) {
        assertThat(tipo.contentType()).isEqualTo(contentType);
        assertThat(tipo.extension()).isEqualTo(extension);
    }

    @Test
    @DisplayName("Un archivo nulo no es una imagen")
    void rechazaUnArchivoNulo() {
        assertThatThrownBy(() -> validador.validar(null)).isInstanceOf(ImagenInvalidaException.class);
    }

    @Test
    @DisplayName("Un archivo que no se puede leer es una imagen inválida")
    void rechazaUnArchivoIlegible() {
        MockMultipartFile ilegible = new MockMultipartFile("imagenes", "a.jpg", "image/jpeg", new byte[] {1}) {
            @Override
            public InputStream getInputStream() throws IOException {
                throw new IOException("disco dañado");
            }
        };

        assertThatThrownBy(() -> validador.validar(ilegible))
                .isInstanceOf(ImagenInvalidaException.class)
                .hasMessageContaining("No se pudo leer");
    }

    @ParameterizedTest(name = "un tamaño máximo de {0} bytes no es válido")
    @ValueSource(longs = {0, -1})
    void elTamanoMaximoDebeSerPositivo(long tamano) {
        assertThatThrownBy(() -> new ValidadorImagen(tamano)).isInstanceOf(IllegalArgumentException.class);
    }

    private static InputStream bytes(String hex) {
        return new ByteArrayInputStream(HexFormat.of().parseHex(hex));
    }
}
