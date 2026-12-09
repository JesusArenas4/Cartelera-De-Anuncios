package com.groseritas.publicaciones_service.service;

import com.groseritas.publicaciones_service.config.AlmacenamientoS3Properties;
import com.groseritas.publicaciones_service.dominio.publicacion.ValidadorImagen;
import com.groseritas.publicaciones_service.dominio.publicacion.ValidadorImagen.ImagenValidada;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class AlmacenImagenesService {

    private static final Logger log = LoggerFactory.getLogger(AlmacenImagenesService.class);

    private final S3Client s3Client;
    private final ValidadorImagen validadorImagen;
    private final String bucket;
    private final boolean crearBucketAutomaticamente;

    public AlmacenImagenesService(
            S3Client s3Client,
            ValidadorImagen validadorImagen,
            AlmacenamientoS3Properties properties) {
        this.s3Client = s3Client;
        this.validadorImagen = validadorImagen;
        this.bucket = properties.bucket();
        this.crearBucketAutomaticamente = properties.crearBucketAutomaticamente();
    }

    @PostConstruct
    public void inicializarBucket() {
        if (!crearBucketAutomaticamente) {
            return;
        }
        asegurarBucketPrivado();
    }

    public void asegurarBucketPrivado() {
        try {
            s3Client.headBucket(HeadBucketRequest.builder().bucket(bucket).build());
        } catch (NoSuchBucketException e) {
            s3Client.createBucket(CreateBucketRequest.builder().bucket(bucket).build());
            log.info("Bucket privado '{}' creado en almacenamiento S3.", bucket);
        }
    }

    /**
     * Valida todas las imágenes primero y luego las sube con claves UUID.
     * Si una subida falla a mitad, elimina los objetos previamente subidos en esta operación.
     */
    public List<String> subirImagenes(List<MultipartFile> archivos) {
        List<ImagenValidada> validadas = validadorImagen.validarTodas(archivos);
        if (validadas.isEmpty()) {
            return List.of();
        }

        List<String> clavesSubidas = new ArrayList<>(validadas.size());
        try {
            for (ImagenValidada imagen : validadas) {
                String clave = generarClave(imagen);
                subirUna(imagen, clave);
                clavesSubidas.add(clave);
            }
            return List.copyOf(clavesSubidas);
        } catch (RuntimeException e) {
            eliminarSilenciosamente(clavesSubidas);
            throw e;
        }
    }

    public void eliminarSilenciosamente(List<String> claves) {
        if (claves == null || claves.isEmpty()) {
            return;
        }
        for (String clave : claves) {
            try {
                s3Client.deleteObject(DeleteObjectRequest.builder()
                        .bucket(bucket)
                        .key(clave)
                        .build());
            } catch (Exception ex) {
                log.warn("No se pudo limpiar el objeto huérfano '{}' en S3: {}", clave, ex.getMessage());
            }
        }
    }

    /**
     * Los bytes y el tipo de una imagen guardada (HU-10), o vacío si el objeto ya no existe.
     * El tipo es el que se guardó al subirla, después de validar los magic bytes (HU-09).
     */
    public Optional<ImagenAlmacenada> leer(String clave) {
        try {
            ResponseBytes<GetObjectResponse> objeto = s3Client.getObjectAsBytes(GetObjectRequest.builder()
                    .bucket(bucket)
                    .key(clave)
                    .build());
            String tipo = objeto.response().contentType();
            return Optional.of(new ImagenAlmacenada(objeto.asByteArray(),
                    tipo == null || tipo.isBlank() ? "application/octet-stream" : tipo));
        } catch (NoSuchKeyException e) {
            log.warn("La imagen con clave '{}' está en la base de datos pero no en S3.", clave);
            return Optional.empty();
        }
    }

    /** Una imagen leída del almacenamiento: su contenido y su tipo MIME. */
    public record ImagenAlmacenada(byte[] contenido, String tipoContenido) {
    }

    private void subirUna(ImagenValidada imagen, String clave) {
        MultipartFile archivo = imagen.archivo();
        PutObjectRequest peticion = PutObjectRequest.builder()
                .bucket(bucket)
                .key(clave)
                .contentType(imagen.tipo().contentType())
                .contentLength(archivo.getSize())
                .build();

        try (InputStream entrada = archivo.getInputStream()) {
            s3Client.putObject(peticion, RequestBody.fromInputStream(entrada, archivo.getSize()));
        } catch (IOException e) {
            throw new IllegalStateException("Error al leer el flujo de la imagen para subir a S3.", e);
        }
    }

    private static String generarClave(ImagenValidada imagen) {
        return "publicaciones/" + UUID.randomUUID() + "." + imagen.tipo().extension();
    }
}