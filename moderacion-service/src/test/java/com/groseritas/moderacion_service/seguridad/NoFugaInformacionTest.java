package com.groseritas.moderacion_service.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.groseritas.moderacion_service.dominio.restriccion.Restriccion;
import com.groseritas.moderacion_service.infraestructura.persistencia.RestriccionEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.RestriccionRepositorio;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Las respuestas de error no le enseñan nada al que ataca (CACM-51, RQ-01): todos los 401 son
 * iguales, todos los 403 son iguales, y un 403 no deja ver si lo que se pidió existe.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TokensDePrueba.Decodificador.class)
class NoFugaInformacionTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private RestriccionRepositorio restricciones;

    @Test
    void todos401SonIgualesSinImportarPorQueFalloElToken() throws Exception {
        List<Map<String, Object>> cuerpos = new ArrayList<>();
        cuerpos.add(cuerpoSinInstance(get("/api/casos")));
        for (String token : List.of(
                TokensDePrueba.vencido("u-1", Roles.AUTOR),
                TokensDePrueba.deOtroEmisor("u-1", Roles.MODERADOR),
                TokensDePrueba.autorQueSeDaRolModerador("u-1"),
                "no-es-un-jwt")) {
            cuerpos.add(cuerpoSinInstance(get("/api/casos").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)));
        }

        assertThat(cuerpos).allSatisfy(cuerpo -> assertThat(cuerpo).isEqualTo(cuerpos.get(0)));
        assertThat(cuerpos.get(0)).containsEntry("status", 401);
    }

    @Test
    void el403NoDejaVerSiElOtroAutorEstaRestringido() throws Exception {
        restricciones.deleteAll();
        restricciones.save(RestriccionEntidad.desde(
                new Restriccion("autor-sancionado", "Spam", Instant.now().plusSeconds(3600))));
        String autor = "Bearer " + TokensDePrueba.de("autor-1", Roles.AUTOR);

        Map<String, Object> restringido = cuerpoSinInstance(
                get("/api/restricciones/autores/autor-sancionado/vigente").header(HttpHeaders.AUTHORIZATION, autor));
        Map<String, Object> sinRestriccion = cuerpoSinInstance(
                get("/api/restricciones/autores/autor-limpio/vigente").header(HttpHeaders.AUTHORIZATION, autor));
        Map<String, Object> casos = cuerpoSinInstance(
                post("/api/casos/9/resolucion").header(HttpHeaders.AUTHORIZATION, autor));

        assertThat(restringido).isEqualTo(sinRestriccion).isEqualTo(casos).containsEntry("status", 403);
        restricciones.deleteAll();
    }

    private Map<String, Object> cuerpoSinInstance(MockHttpServletRequestBuilder peticion) throws Exception {
        String cuerpo = mvc.perform(peticion).andReturn().getResponse().getContentAsString();
        Map<String, Object> problema = new HashMap<>(
                JSON.readValue(cuerpo, new TypeReference<Map<String, Object>>() {
                }));
        // instance es la ruta que pidió el propio cliente: no revela nada que no sepa.
        problema.remove("instance");
        return problema;
    }
}
