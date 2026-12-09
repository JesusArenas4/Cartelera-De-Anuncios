package com.groseritas.publicaciones_service.controller;

import com.groseritas.publicaciones_service.aplicacion.VerificadorRestriccion;
import com.groseritas.publicaciones_service.repository.PublicacionRepository;
import com.groseritas.publicaciones_service.service.AlmacenImagenesService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CrearPublicacionImagenesControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PublicacionRepository publicacionRepository;

    @MockitoBean
    private S3Client s3Client;

    @MockitoBean
    private VerificadorRestriccion verificadorRestriccion;

    @Autowired
    private AlmacenImagenesService almacenImagenesService;

    private static RequestPostProcessor autor(UUID sub) {
        return jwt().jwt(token -> token.subject(sub.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_autor"));
    }

    @BeforeEach
    void preparar() {
        publicacionRepository.deleteAll();
        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build());
    }

    @Test
    void publicarConHastaTresImagenesResponde201YDevuelveClaves() throws Exception {
        UUID autorId = UUID.randomUUID();
        MockMultipartFile img1 = jpeg("1.jpg");
        MockMultipartFile img2 = png("2.png");

        mockMvc.perform(multipart("/api/publicaciones")
                        .file(img1)
                        .file(img2)
                        .param("titulo", "Monitor 27 pulgadas")
                        .param("cuerpo", "En perfecto estado con caja")
                        .param("categoria", "COMPRA_VENTA")
                        .with(autor(autorId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.titulo").value("Monitor 27 pulgadas"))
                .andExpect(jsonPath("$.imagenes.length()").value(2));
    }

    @Test
    void publicarConCuartaImagenResponde400ProblemDetail() throws Exception {
        mockMvc.perform(multipart("/api/publicaciones")
                        .file(jpeg("1.jpg"))
                        .file(jpeg("2.jpg"))
                        .file(jpeg("3.jpg"))
                        .file(jpeg("4.jpg"))
                        .param("titulo", "Demasiadas fotos")
                        .param("cuerpo", "Debe fallar con 400")
                        .param("categoria", "GENERAL")
                        .with(autor(UUID.randomUUID())))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void publicarConArchivoNoImagenResponde400ProblemDetail() throws Exception {
        MockMultipartFile texto = new MockMultipartFile(
                "imagenes", "documento.jpg", "image/jpeg", "no soy una imagen".getBytes());

        mockMvc.perform(multipart("/api/publicaciones")
                        .file(texto)
                        .param("titulo", "Archivo inválido")
                        .param("cuerpo", "Debe fallar con 400")
                        .param("categoria", "GENERAL")
                        .with(autor(UUID.randomUUID())))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400));
    }

    private static MockMultipartFile jpeg(String nombre) {
        return new MockMultipartFile(
                "imagenes", nombre, "image/jpeg",
                new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10}
        );
    }

    private static MockMultipartFile png(String nombre) {
        return new MockMultipartFile(
                "imagenes", nombre, "image/png",
                new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00}
        );
    }
}