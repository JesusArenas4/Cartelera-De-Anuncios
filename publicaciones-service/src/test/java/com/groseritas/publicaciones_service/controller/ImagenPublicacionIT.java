package com.groseritas.publicaciones_service.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.containers.MinIOContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import com.groseritas.publicaciones_service.aplicacion.VerificadorRestriccion;
import com.groseritas.publicaciones_service.dto.CrearPublicacionRequest;
import com.groseritas.publicaciones_service.dto.PublicacionResponse;
import com.groseritas.publicaciones_service.repository.PublicacionRepository;
import com.groseritas.publicaciones_service.service.PublicacionService;

/**
 * HU-10 de punta a punta, con un MinIO real: las dos imágenes de una publicación se descargan
 * por el servicio, y en cuanto la publicación se oculta dejan de servirse (RQ-01).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class ImagenPublicacionIT {

    private static final String BUCKET = "publicaciones-imagenes-hu10";

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10, 0x4A, 0x46};
    private static final byte[] PNG = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x01, 0x02};

    @Container
    // minio/minio ya no se publica en Docker Hub: el fork de pgsty es compatible (mismo binario y API).
    static final MinIOContainer minio = new MinIOContainer(
            DockerImageName.parse("pgsty/minio:RELEASE.2026-08-04T00-00-00Z").asCompatibleSubstituteFor("minio/minio"));

    @DynamicPropertySource
    static void configurarMinio(DynamicPropertyRegistry registry) {
        registry.add("almacenamiento.s3.endpoint", minio::getS3URL);
        registry.add("almacenamiento.s3.access-key", minio::getUserName);
        registry.add("almacenamiento.s3.secret-key", minio::getPassword);
        registry.add("almacenamiento.s3.bucket", () -> BUCKET);
        registry.add("almacenamiento.s3.crear-bucket-automaticamente", () -> "true");
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private PublicacionService publicacionService;

    @Autowired
    private PublicacionRepository publicacionRepository;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoBean
    private VerificadorRestriccion verificadorRestriccion;

    private long id;

    @BeforeEach
    void publicarConDosImagenes() {
        publicacionRepository.deleteAll();
        PublicacionResponse creada = publicacionService.crear(
                new CrearPublicacionRequest("Bicicleta de ruta", "Con dos fotos", "GENERAL"),
                List.of(new MockMultipartFile("imagenes", "1.jpg", "image/jpeg", JPEG),
                        new MockMultipartFile("imagenes", "2.png", "image/png", PNG)),
                UUID.randomUUID());
        id = creada.id();
    }

    @Test
    void lasDosImagenesSeDescarganConSuTipoYSinGuardarseEnCache() throws Exception {
        mvc.perform(get("/api/publicaciones/{id}/imagenes/0", id).with(usuario("ROLE_autor")))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"))
                .andExpect(content().bytes(JPEG))
                .andExpect(header().string("Cache-Control", "no-store"));

        mvc.perform(get("/api/publicaciones/{id}/imagenes/1", id).with(usuario("ROLE_moderador")))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(PNG));
    }

    @Test
    void lasDeUnaPublicacionOcultaNoSeSirvenYResponden404ComoSiNoExistiera() throws Exception {
        jdbc.update("update publicaciones set estado = 'OCULTA' where id = ?", id);

        for (int indice : new int[] {0, 1}) {
            mvc.perform(get("/api/publicaciones/{id}/imagenes/{indice}", id, indice).with(usuario("ROLE_autor")))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.detail").value("La imagen no existe"));
        }
        mvc.perform(get("/api/publicaciones/{id}/imagenes/0", 999_999).with(usuario("ROLE_autor")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("La imagen no existe"));
    }

    @Test
    void unaPosicionSinImagenResponde404() throws Exception {
        mvc.perform(get("/api/publicaciones/{id}/imagenes/2", id).with(usuario("ROLE_autor")))
                .andExpect(status().isNotFound());
    }

    @Test
    void sinTokenResponde401() throws Exception {
        mvc.perform(get("/api/publicaciones/{id}/imagenes/0", id))
                .andExpect(status().isUnauthorized());
    }

    private static RequestPostProcessor usuario(String rol) {
        return jwt().jwt(token -> token.subject(UUID.randomUUID().toString()))
                .authorities(new SimpleGrantedAuthority(rol));
    }
}
