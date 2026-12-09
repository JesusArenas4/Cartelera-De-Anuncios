package com.groseritas.publicaciones_service.dominio.publicacion;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

@Component
public class ValidadorImagen {

    public static final int MAX_IMAGENES = 3;
    public static final long TAMANO_MAXIMO_DEFECTO = 5L * 1024 * 1024; // 5 MB

    public enum TipoImagen {
        JPEG("image/jpeg", "jpg"),
        PNG("image/png", "png"),
        WEBP("image/webp", "webp"),
        GIF("image/gif", "gif");

        private final String contentType;
        private final String extension;

        TipoImagen(String contentType, String extension) {
            this.contentType = contentType;
            this.extension = extension;
        }

        public String contentType() {
            return contentType;
        }

        public String extension() {
            return extension;
        }
    }

    public record ImagenValidada(MultipartFile archivo, TipoImagen tipo) {
    }

    private final long tamanoMaximoBytes;

    public ValidadorImagen(@Value("${imagenes.tamano-maximo-bytes:5242880}") long tamanoMaximoBytes) {
        if (tamanoMaximoBytes <= 0) {
            throw new IllegalArgumentException("El tamaño máximo de imagen debe ser positivo.");
        }
        this.tamanoMaximoBytes = tamanoMaximoBytes;
    }

    public List<ImagenValidada> validarTodas(List<MultipartFile> archivos) {
        if (archivos == null || archivos.isEmpty()) {
            return List.of();
        }
        if (archivos.size() > MAX_IMAGENES) {
            throw new LimiteImagenesException(MAX_IMAGENES);
        }

        List<ImagenValidada> validadas = new ArrayList<>(archivos.size());
        for (MultipartFile archivo : archivos) {
            validadas.add(validar(archivo));
        }
        return List.copyOf(validadas);
    }

    public ImagenValidada validar(MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) {
            throw new ImagenInvalidaException("El archivo de imagen está vacío.");
        }
        if (archivo.getSize() > tamanoMaximoBytes) {
            long maxMb = Math.max(1, tamanoMaximoBytes / (1024 * 1024));
            throw new ImagenInvalidaException("La imagen supera el tamaño máximo permitido de " + maxMb + " MB.");
        }

        try (InputStream entrada = archivo.getInputStream()) {
            TipoImagen tipo = detectarTipoReal(entrada);
            return new ImagenValidada(archivo, tipo);
        } catch (IOException e) {
            throw new ImagenInvalidaException("No se pudo leer el contenido del archivo de imagen.");
        }
    }

    public TipoImagen detectarTipoReal(InputStream entrada) throws IOException {
        byte[] cabecera = entrada.readNBytes(12);
        if (esJpeg(cabecera)) {
            return TipoImagen.JPEG;
        }
        if (esPng(cabecera)) {
            return TipoImagen.PNG;
        }
        if (esGif(cabecera)) {
            return TipoImagen.GIF;
        }
        if (esWebp(cabecera)) {
            return TipoImagen.WEBP;
        }
        throw new ImagenInvalidaException(
                "Formato de imagen no válido. Solo se permiten archivos JPEG, PNG, WEBP o GIF.");
    }

    private static boolean esJpeg(byte[] b) {
        return b.length >= 3
                && (b[0] & 0xFF) == 0xFF
                && (b[1] & 0xFF) == 0xD8
                && (b[2] & 0xFF) == 0xFF;
    }

    private static boolean esPng(byte[] b) {
        return b.length >= 8
                && (b[0] & 0xFF) == 0x89
                && b[1] == 0x50 // P
                && b[2] == 0x4E // N
                && b[3] == 0x47 // G
                && b[4] == 0x0D
                && b[5] == 0x0A
                && b[6] == 0x1A
                && b[7] == 0x0A;
    }

    private static boolean esGif(byte[] b) {
        if (b.length < 6) {
            return false;
        }
        return b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8'
                && (b[4] == '7' || b[4] == '9') && b[5] == 'a';
    }

    private static boolean esWebp(byte[] b) {
        if (b.length < 12) {
            return false;
        }
        return b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P';
    }
}