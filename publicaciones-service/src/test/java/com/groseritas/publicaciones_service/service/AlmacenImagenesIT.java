package com.groseritas.publicaciones_service.service;

import com.groseritas.publicaciones_service.aplicacion.VerificadorRestriccion;
import com.groseritas.publicaciones_service.dominio.publicacion.ImagenInvalidaException;
import com.groseritas.publicaciones_service.dominio.publicacion.LimiteImagenesException;
import com.groseritas.publicaciones_service.dto.CrearPublicacionRequest;
import com.groseritas.publicaciones_service.dto.PublicacionResponse;
import com.groseritas.publicaciones_service.repository.PublicacionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.MinIOContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class AlmacenImagenesIT {

    private static final String BUCKET = "publicaciones-imagenes-it";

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
    private PublicacionService publicacionService;

    @Autowired
    private PublicacionRepository publicacionRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private S3Client s3Client;

    @MockitoBean
    private VerificadorRestriccion verificadorRestriccion;

    @BeforeEach
    void preparar() {
        publicacionRepository.deleteAll();
        var existentes = s3Client.listObjectsV2(ListObjectsV2Request.builder().bucket(BUCKET).build());
        existentes.contents().forEach(obj ->
                s3Client.deleteObject(b -> b.bucket(BUCKET).key(obj.key())));
        SecurityContextHolder.getContext().setAuthentication(
                new TestingAuthenticationToken(UUID.randomUUID().toString(), null, "ROLE_autor"));
    }

    @Test
    void creaBucketPrivadoSubeTresImagenesYGuardaSoloClavesEnBaseDeDatos() throws Exception {
        assertThat(s3Client.headBucket(HeadBucketRequest.builder().bucket(BUCKET).build())).isNotNull();

        byte[] bytesJpeg = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10, 0x4A, 0x46};
        byte[] bytesPng = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x01, 0x02};
        byte[] bytesWebp = new byte[]{'R', 'I', 'F', 'F', 0x24, 0x00, 0x00, 0x00, 'W', 'E', 'B', 'P', 'V'};

        UUID autorId = UUID.randomUUID();
        PublicacionResponse creada = publicacionService.crear(
                new CrearPublicacionRequest("Bicicleta ruta", "Con 3 fotos reales", "COMPRA_VENTA"),
                List.of(
                        new MockMultipartFile("imagenes", "1.jpg", "image/jpeg", bytesJpeg),
                        new MockMultipartFile("imagenes", "2.png", "image/png", bytesPng),
                        new MockMultipartFile("imagenes", "3.webp", "image/webp", bytesWebp)
                ),
                autorId
        );

        assertThat(creada.imagenes()).hasSize(3);

        List<String> clavesEnBd = jdbcTemplate.queryForList(
                "SELECT clave_objeto FROM publicacion_imagenes WHERE publicacion_id = ? ORDER BY orden",
                String.class,
                creada.id()
        );
        assertThat(clavesEnBd).containsExactlyElementsOf(creada.imagenes());

        byte[] descargado0 = s3Client.getObjectAsBytes(
                GetObjectRequest.builder().bucket(BUCKET).key(clavesEnBd.get(0)).build()).asByteArray();
        assertThat(descargado0).isEqualTo(bytesJpeg);
    }

    @Test
    void cuartaImagenOArchivoInvalidoNoDejaObjetosNiClavesHuerfanas() {
        MockMultipartFile foto = new MockMultipartFile(
                "imagenes", "ok.jpg", "image/jpeg",
                new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0}
        );

        assertThrows(LimiteImagenesException.class, () -> publicacionService.crear(
                new CrearPublicacionRequest("Cuatro fotos", "Debe fallar", "GENERAL"),
                List.of(foto, foto, foto, foto),
                UUID.randomUUID()
        ));

        MockMultipartFile noEsImagen = new MockMultipartFile(
                "imagenes", "fake.png", "image/png", "contenido-no-imagen".getBytes());

        assertThrows(ImagenInvalidaException.class, () -> publicacionService.crear(
                new CrearPublicacionRequest("Archivo falso", "Debe fallar", "GENERAL"),
                List.of(foto, noEsImagen),
                UUID.randomUUID()
        ));

        assertThat(publicacionRepository.count()).isZero();
        var objetosEnMinio = s3Client.listObjectsV2(ListObjectsV2Request.builder().bucket(BUCKET).build());
        assertThat(objetosEnMinio.contents()).isEmpty();
    }
}