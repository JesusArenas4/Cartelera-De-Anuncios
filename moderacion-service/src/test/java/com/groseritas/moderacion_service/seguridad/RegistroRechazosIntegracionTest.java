package com.groseritas.moderacion_service.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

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
        mvc.perform(get("/api/casos"));

        assertThat(ultimoRechazo(salida))
                .containsEntry("servicio", "moderacion-service")
                .containsEntry("estado", 401)
                .containsEntry("motivo", "SIN_TOKEN")
                .containsEntry("usuario", "anonimo")
                .containsEntry("metodo", "GET")
                .containsEntry("endpoint", "/api/casos")
                .containsKeys("fecha", "ip", "roles");
    }

    @Test
    void tokenVencidoRegistraTokenInvalidoSinEscribirElToken(CapturedOutput salida) throws Exception {
        String vencido = TokensDePrueba.vencido("autor-7", Roles.AUTOR);

        mvc.perform(get("/api/casos").header(HttpHeaders.AUTHORIZATION, "Bearer " + vencido));

        assertThat(ultimoRechazo(salida))
                .containsEntry("motivo", "TOKEN_INVALIDO")
                .containsEntry("usuario", "anonimo");
        assertThat(salida.getOut()).doesNotContain(vencido).doesNotContain(vencido.split("\\.")[1]);
    }

    @Test
    void elAutorQueEntraALaColaQuedaRegistradoConSuSub(CapturedOutput salida) throws Exception {
        mvc.perform(get("/api/casos").header(HttpHeaders.AUTHORIZATION, "Bearer " + TokensDePrueba.de("autor-7", Roles.AUTOR)));

        assertThat(ultimoRechazo(salida))
                .containsEntry("estado", 403)
                .containsEntry("motivo", "SIN_PERMISO")
                .containsEntry("usuario", "autor-7")
                .containsEntry("roles", List.of("autor"));
    }

    /** Suplantación: el rechazo lo decide el controlador (propiedad), no la matriz por rol. */
    @Test
    void elAutorQuePideLaRestriccionDeOtroQuedaRegistrado(CapturedOutput salida) throws Exception {
        mvc.perform(get("/api/restricciones/autores/autor-ajeno/vigente")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + TokensDePrueba.de("autor-7", Roles.AUTOR)));

        assertThat(ultimoRechazo(salida))
                .containsEntry("estado", 403)
                .containsEntry("motivo", "SIN_PERMISO")
                .containsEntry("usuario", "autor-7")
                .containsEntry("endpoint", "/api/restricciones/autores/autor-ajeno/vigente");
    }

    @Test
    void unaPeticionPermitidaNoSeRegistra(CapturedOutput salida) throws Exception {
        mvc.perform(get("/api/restricciones/autores/autor-7/vigente")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + TokensDePrueba.de("autor-7", Roles.AUTOR)));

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
