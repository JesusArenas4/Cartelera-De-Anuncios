package com.groseritas.publicaciones_service.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Cada 401 y 403 deja una línea JSON en el logger seguridad.rechazos (CACM-51, RQ-01). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TokensDePrueba.Decodificador.class)
@ExtendWith(OutputCaptureExtension.class)
class RegistroRechazosIntegracionTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private MockMvc mvc;

    @Test
    void sinTokenRegistraAnonimoConMotivoSinToken(CapturedOutput salida) throws Exception {
        mvc.perform(get("/api/publicaciones"));

        Map<String, Object> rechazo = ultimoRechazo(salida);
        assertThat(rechazo)
                .containsEntry("servicio", "publicaciones-service")
                .containsEntry("estado", 401)
                .containsEntry("motivo", "SIN_TOKEN")
                .containsEntry("usuario", "anonimo")
                .containsEntry("roles", List.of())
                .containsEntry("metodo", "GET")
                .containsEntry("endpoint", "/api/publicaciones")
                .containsKeys("fecha", "ip");
    }

    @Test
    void tokenVencidoRegistraTokenInvalidoSinEscribirElToken(CapturedOutput salida) throws Exception {
        String vencido = TokensDePrueba.vencido("autor-7", Roles.AUTOR);

        mvc.perform(get("/api/publicaciones").header(HttpHeaders.AUTHORIZATION, "Bearer " + vencido));

        Map<String, Object> rechazo = ultimoRechazo(salida);
        assertThat(rechazo)
                .containsEntry("estado", 401)
                .containsEntry("motivo", "TOKEN_INVALIDO")
                .containsEntry("usuario", "anonimo");
        assertThat(salida.getOut()).doesNotContain(vencido).doesNotContain(vencido.split("\\.")[1]);
    }

    @Test
    void firmaAlteradaQuedaComoTokenInvalidoYNoComoModerador(CapturedOutput salida) throws Exception {
        String alterado = TokensDePrueba.autorQueSeDaRolModerador("autor-7");

        mvc.perform(get("/api/test-comunicacion/autor/x").header(HttpHeaders.AUTHORIZATION, "Bearer " + alterado));

        assertThat(ultimoRechazo(salida))
                .containsEntry("motivo", "TOKEN_INVALIDO")
                .containsEntry("usuario", "anonimo")
                .containsEntry("roles", List.of());
    }

    @Test
    void rolEquivocadoRegistraElSubYSusRoles(CapturedOutput salida) throws Exception {
        mvc.perform(post("/api/publicaciones")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + TokensDePrueba.de("mod-3", Roles.MODERADOR))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"));

        assertThat(ultimoRechazo(salida))
                .containsEntry("estado", 403)
                .containsEntry("motivo", "SIN_PERMISO")
                .containsEntry("usuario", "mod-3")
                .containsEntry("roles", List.of("moderador"))
                .containsEntry("metodo", "POST")
                .containsEntry("endpoint", "/api/publicaciones");
    }

    @Test
    void noRegistraLaQueryStringNiElCuerpo(CapturedOutput salida) throws Exception {
        mvc.perform(post("/api/publicaciones?correo=alguien%40correo.com")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + TokensDePrueba.de("mod-3", Roles.MODERADOR))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"titulo\":\"texto-privado-del-cuerpo\"}"));

        assertThat(ultimoRechazo(salida)).containsEntry("endpoint", "/api/publicaciones");
        assertThat(salida.getOut()).doesNotContain("alguien").doesNotContain("texto-privado-del-cuerpo");
    }

    @Test
    void unaPeticionPermitidaNoSeRegistra(CapturedOutput salida) throws Exception {
        mvc.perform(get("/api/test-comunicacion/no-existe")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + TokensDePrueba.de("mod-3", Roles.MODERADOR)));

        assertThat(lineasDeRechazo(salida)).isEmpty();
    }

    private static Map<String, Object> ultimoRechazo(CapturedOutput salida) {
        List<String> lineas = lineasDeRechazo(salida);
        assertThat(lineas).as("líneas de %s en la consola", RegistroRechazos.LOGGER).isNotEmpty();
        String linea = lineas.get(lineas.size() - 1);
        return JSON.readValue(linea.substring(linea.indexOf('{')), new TypeReference<Map<String, Object>>() {
        });
    }

    private static List<String> lineasDeRechazo(CapturedOutput salida) {
        return salida.getOut().lines()
                .filter(linea -> linea.contains(RegistroRechazos.LOGGER) && linea.contains("{\"fecha\""))
                .toList();
    }
}
