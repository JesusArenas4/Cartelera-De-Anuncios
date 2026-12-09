package com.groseritas.publicaciones_service.service;

import com.groseritas.publicaciones_service.config.AlmacenamientoS3Properties;
import com.groseritas.publicaciones_service.dominio.publicacion.ImagenInvalidaException;
import com.groseritas.publicaciones_service.dominio.publicacion.ValidadorImagen;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AlmacenImagenesServiceTest {

    @Mock
    private S3Client s3Client;

    private AlmacenImagenesService servicio;

    @BeforeEach
    void setUp() {
        AlmacenamientoS3Properties props = new AlmacenamientoS3Properties(
                "http://localhost:9000",
                "us-east-1",
                "minioadmin",
                "minioadmin",
                "publicaciones-imagenes",
                false
        );
        servicio = new AlmacenImagenesService(s3Client, new ValidadorImagen(5 * 1024 * 1024), props);
    }

    @Test
    void leeLosBytesYElTipoGuardadoDeUnaImagen() {
        byte[] bytes = {(byte) 0x89, 0x50, 0x4E, 0x47};
        when(s3Client.getObjectAsBytes(any(GetObjectRequest.class))).thenReturn(ResponseBytes.fromByteArray(
                GetObjectResponse.builder().contentType("image/png").build(), bytes));

        Optional<AlmacenImagenesService.ImagenAlmacenada> imagen = servicio.leer("publicaciones/x.png");

        assertTrue(imagen.isPresent());
        assertArrayEquals(bytes, imagen.get().contenido());
        assertEquals("image/png", imagen.get().tipoContenido());
    }

    @Test
    void leerUnObjetoQueYaNoExisteDevuelveVacio() {
        when(s3Client.getObjectAsBytes(any(GetObjectRequest.class)))
                .thenThrow(NoSuchKeyException.builder().message("no existe").build());

        assertTrue(servicio.leer("publicaciones/borrada.png").isEmpty());
    }

    @Test
    void subeImagenesConClavesUuidYDevuelveSoloLasClaves() {
        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build());

        List<String> claves = servicio.subirImagenes(List.of(jpegValido("a.jpg"), pngValido("b.png")));

        assertEquals(2, claves.size());
        assertTrue(claves.get(0).matches("^publicaciones/[0-9a-f\\-]{36}\\.jpg$"));
        assertTrue(claves.get(1).matches("^publicaciones/[0-9a-f\\-]{36}\\.png$"));
        assertNotEquals(claves.get(0), claves.get(1));
        verify(s3Client, times(2)).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    @Test
    void siSegundaImagenFallaAlSubirEliminaLaPrimeraParaNoDejarObjetosSueltos() {
        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build())
                .thenThrow(S3Exception.builder().message("Fallo de red en MinIO").build());

        assertThrows(S3Exception.class,
                () -> servicio.subirImagenes(List.of(jpegValido("1.jpg"), pngValido("2.png"))));

        ArgumentCaptor<PutObjectRequest> putCaptor = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client, times(2)).putObject(putCaptor.capture(), any(RequestBody.class));
        String clavePrimera = putCaptor.getAllValues().get(0).key();

        ArgumentCaptor<DeleteObjectRequest> deleteCaptor = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3Client, times(1)).deleteObject(deleteCaptor.capture());
        assertEquals(clavePrimera, deleteCaptor.getValue().key());
        assertEquals("publicaciones-imagenes", deleteCaptor.getValue().bucket());
    }

    @Test
    void siUnaImagenEsInvalidaNoSubeNingunaAS3() {
        MockMultipartFile invalida = new MockMultipartFile("imagenes", "nota.txt", "text/plain", "hola".getBytes());

        assertThrows(ImagenInvalidaException.class,
                () -> servicio.subirImagenes(List.of(jpegValido("1.jpg"), invalida)));

        verifyNoInteractions(s3Client);
    }

    private static MockMultipartFile jpegValido(String nombre) {
        return new MockMultipartFile(
                "imagenes", nombre, "image/jpeg",
                new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10}
        );
    }

    private static MockMultipartFile pngValido(String nombre) {
        return new MockMultipartFile(
                "imagenes", nombre, "image/png",
                new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00}
        );
    }
}