package com.groseritas.publicaciones_service.dominio.publicacion;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ValidadorImagenTest {

    private final ValidadorImagen validador = new ValidadorImagen(1024); // 1 KB para pruebas

    @Test
    void aceptaEntreCeroYTresImagenesValidas() {
        assertTrue(validador.validarTodas(List.of()).isEmpty());
        assertTrue(validador.validarTodas(null).isEmpty());

        List<MultipartFile> tres = List.of(
                imagenJpeg("foto1.jpg"),
                imagenPng("foto2.png"),
                imagenWebp("foto3.webp")
        );

        var resultado = validador.validarTodas(tres);
        assertEquals(3, resultado.size());
        assertEquals(ValidadorImagen.TipoImagen.JPEG, resultado.get(0).tipo());
        assertEquals(ValidadorImagen.TipoImagen.PNG, resultado.get(1).tipo());
        assertEquals(ValidadorImagen.TipoImagen.WEBP, resultado.get(2).tipo());
    }

    @Test
    void aceptaGifValido() {
        var resultado = validador.validar(imagenGif("animacion.gif"));
        assertEquals(ValidadorImagen.TipoImagen.GIF, resultado.tipo());
    }

    @Test
    void rechazaCuartaImagenConLimiteImagenesException() {
        List<MultipartFile> cuatro = List.of(
                imagenJpeg("1.jpg"),
                imagenJpeg("2.jpg"),
                imagenJpeg("3.jpg"),
                imagenJpeg("4.jpg")
        );

        assertThrows(LimiteImagenesException.class, () -> validador.validarTodas(cuatro));
    }

    @Test
    void rechazaArchivoQueNoEsImagenAunqueTengaExtensionYContentTypeDeImagen() {
        MockMultipartFile falso = new MockMultipartFile(
                "imagenes",
                "virus.jpg",
                "image/jpeg",
                "Esto es texto plano, no una imagen real".getBytes()
        );

        assertThrows(ImagenInvalidaException.class, () -> validador.validar(falso));
    }

    @Test
    void rechazaImagenVacia() {
        MockMultipartFile vacio = new MockMultipartFile("imagenes", "vacia.png", "image/png", new byte[0]);
        assertThrows(ImagenInvalidaException.class, () -> validador.validar(vacio));
    }

    @Test
    void rechazaImagenQueSuperaElTamanoMaximo() {
        byte[] gigante = new byte[2048];
        gigante[0] = (byte) 0xFF;
        gigante[1] = (byte) 0xD8;
        gigante[2] = (byte) 0xFF;
        MockMultipartFile pesada = new MockMultipartFile("imagenes", "grande.jpg", "image/jpeg", gigante);

        assertThrows(ImagenInvalidaException.class, () -> validador.validar(pesada));
    }

    private static MockMultipartFile imagenJpeg(String nombre) {
        return new MockMultipartFile(
                "imagenes", nombre, "image/jpeg",
                new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10}
        );
    }

    private static MockMultipartFile imagenPng(String nombre) {
        return new MockMultipartFile(
                "imagenes", nombre, "image/png",
                new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00}
        );
    }

    private static MockMultipartFile imagenGif(String nombre) {
        return new MockMultipartFile(
                "imagenes", nombre, "image/gif",
                new byte[]{'G', 'I', 'F', '8', '9', 'a', 0x01, 0x00}
        );
    }

    private static MockMultipartFile imagenWebp(String nombre) {
        return new MockMultipartFile(
                "imagenes", nombre, "image/webp",
                new byte[]{'R', 'I', 'F', 'F', 0x24, 0x00, 0x00, 0x00, 'W', 'E', 'B', 'P', 'V'}
        );
    }
}