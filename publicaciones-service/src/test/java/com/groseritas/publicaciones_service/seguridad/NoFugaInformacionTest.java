package com.groseritas.publicaciones_service.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.lang.reflect.Field;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Las respuestas de error no le enseñan nada al que ataca (CACM-51, RQ-01): todos los 401 son
 * iguales sin importar por qué falló el token, todos los 403 son iguales sin importar el
 * endpoint, y ninguna respuesta de este servicio lleva la identidad de quien reportó.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TokensDePrueba.Decodificador.class)
class NoFugaInformacionTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String PAQUETE_DTO = "com.groseritas.publicaciones_service.dto";

    @Autowired
    private MockMvc mvc;

    @Test
    void todos401SonIgualesSinImportarPorQueFalloElToken() throws Exception {
        List<Map<String, Object>> cuerpos = new ArrayList<>();
        cuerpos.add(cuerpoSinInstance(get("/api/publicaciones")));
        for (String token : List.of(
                TokensDePrueba.vencido("u-1", Roles.AUTOR),
                TokensDePrueba.deOtroEmisor("u-1", Roles.AUTOR),
                TokensDePrueba.autorQueSeDaRolModerador("u-1"),
                "no-es-un-jwt")) {
            cuerpos.add(cuerpoSinInstance(get("/api/publicaciones").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)));
        }

        assertThat(cuerpos).allSatisfy(cuerpo -> assertThat(cuerpo).isEqualTo(cuerpos.get(0)));
        assertThat(cuerpos.get(0)).containsEntry("status", 401);
    }

    @Test
    void todos403SonIgualesSinImportarElEndpointNiLoQuePida() throws Exception {
        String moderador = "Bearer " + TokensDePrueba.de("mod-1", Roles.MODERADOR);
        String autor = "Bearer " + TokensDePrueba.de("autor-1", Roles.AUTOR);

        List<Map<String, Object>> cuerpos = Stream.of(
                        post("/api/publicaciones").header(HttpHeaders.AUTHORIZATION, moderador),
                        post("/api/publicaciones/1/comentarios").header(HttpHeaders.AUTHORIZATION, moderador),
                        post("/api/publicaciones/999999/reportes").header(HttpHeaders.AUTHORIZATION, moderador),
                        get("/api/test-comunicacion/autor/x").header(HttpHeaders.AUTHORIZATION, autor))
                .map(peticion -> peticion.contentType(MediaType.APPLICATION_JSON).content("{}"))
                .map(this::cuerpoSinInstanceSinExcepcion)
                .toList();

        assertThat(cuerpos).allSatisfy(cuerpo -> assertThat(cuerpo).isEqualTo(cuerpos.get(0)));
        assertThat(cuerpos.get(0)).containsEntry("status", 403);
    }

    @Test
    void ningunaRespuestaLlevaLaIdentidadDeQuienReporto() throws Exception {
        ClassPathScanningCandidateComponentProvider escaner = new ClassPathScanningCandidateComponentProvider(false);
        escaner.addIncludeFilter((lector, fabrica) -> true);

        List<String> encontrados = new ArrayList<>();
        var candidatos = escaner.findCandidateComponents(PAQUETE_DTO);
        assertThat(candidatos).as("DTOs en %s", PAQUETE_DTO).isNotEmpty();
        for (var candidato : candidatos) {
            Class<?> dto = Class.forName(candidato.getBeanClassName());
            for (String nombre : nombresDeCampos(dto)) {
                if (nombre.toLowerCase().contains("reportante")) {
                    encontrados.add(dto.getSimpleName() + "." + nombre);
                }
            }
        }

        assertThat(encontrados).as("campos con la identidad del reportante en respuestas").isEmpty();
    }

    private static List<String> nombresDeCampos(Class<?> tipo) {
        if (tipo.isRecord()) {
            return Stream.of(tipo.getRecordComponents()).map(RecordComponent::getName).toList();
        }
        return Stream.of(tipo.getDeclaredFields()).map(Field::getName).toList();
    }

    private Map<String, Object> cuerpoSinInstanceSinExcepcion(MockHttpServletRequestBuilder peticion) {
        try {
            return cuerpoSinInstance(peticion);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private Map<String, Object> cuerpoSinInstance(MockHttpServletRequestBuilder peticion) throws Exception {
        String cuerpo = mvc.perform(peticion).andReturn().getResponse().getContentAsString();
        Map<String, Object> problema = new java.util.HashMap<>(
                JSON.readValue(cuerpo, new TypeReference<Map<String, Object>>() {
                }));
        // instance es la ruta que pidió el propio cliente: no revela nada que no sepa.
        problema.remove("instance");
        return problema;
    }
}
