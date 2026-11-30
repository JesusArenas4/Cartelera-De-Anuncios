package com.groseritas.publicaciones_service.seguridad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.stream.Stream;

import jakarta.servlet.ServletException;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Matriz de autorización de publicaciones-service (RQ-01).
 *
 * Cada fila se prueba dos veces: con el rol que no le corresponde (espera 403 con ProblemDetail) y
 * con el que sí (la seguridad la deja pasar; lo que responda después es asunto del endpoint).
 *
 * Varias filas apuntan a endpoints que todavía no existen (HU-01, HU-02, ...): la cadena de filtros
 * decide antes de buscar el controlador, así que la regla ya queda probada y la prueba sigue valiendo
 * cuando el endpoint llegue.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TokensDePrueba.Decodificador.class)
class MatrizAutorizacionTest {

    private static final String AUTOR = Roles.AUTOR;
    private static final String MODERADOR = Roles.MODERADOR;

    @Autowired
    private MockMvc mvc;

    /** método, ruta, rol permitido, rol denegado. */
    static Stream<Arguments> filasConRolDenegado() {
        return Stream.of(
                Arguments.of(HttpMethod.POST, "/api/publicaciones", AUTOR, MODERADOR),
                Arguments.of(HttpMethod.POST, "/api/publicaciones/7/comentarios", AUTOR, MODERADOR),
                Arguments.of(HttpMethod.POST, "/api/publicaciones/7/reportes", AUTOR, MODERADOR),
                Arguments.of(HttpMethod.GET, "/api/test-comunicacion/autor/a-1", MODERADOR, AUTOR),
                Arguments.of(HttpMethod.POST, "/api/test-comunicacion/reportar", MODERADOR, AUTOR));
    }

    /** Filas abiertas a los dos roles. */
    static Stream<Arguments> filasParaAmbosRoles() {
        return Stream.of(
                Arguments.of(HttpMethod.GET, "/api/publicaciones"),
                Arguments.of(HttpMethod.GET, "/api/publicaciones/7"),
                Arguments.of(HttpMethod.GET, "/api/publicaciones/7/comentarios"),
                Arguments.of(HttpMethod.PUT, "/api/publicaciones/7"),
                Arguments.of(HttpMethod.DELETE, "/api/publicaciones/7"));
    }

    @ParameterizedTest(name = "{0} {1}: {3} recibe 403")
    @MethodSource("filasConRolDenegado")
    void elRolEquivocadoRecibe403ConProblemDetail(HttpMethod metodo, String ruta, String permitido,
            String denegado) throws Exception {
        mvc.perform(conToken(metodo, ruta, TokensDePrueba.de("u-1", denegado)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.detail").value(RespuestasSeguridad.DETALLE_403))
                .andExpect(jsonPath("$.instance").value(ruta));
    }

    @ParameterizedTest(name = "{0} {1}: {2} pasa la seguridad")
    @MethodSource("filasConRolDenegado")
    void elRolCorrectoPasaLaSeguridad(HttpMethod metodo, String ruta, String permitido, String denegado)
            throws Exception {
        assertPasaLaSeguridad(metodo, ruta, permitido);
    }

    @ParameterizedTest(name = "{0} {1}: autor y moderador pasan la seguridad")
    @MethodSource("filasParaAmbosRoles")
    void ambosRolesPasanLaSeguridad(HttpMethod metodo, String ruta) throws Exception {
        assertPasaLaSeguridad(metodo, ruta, AUTOR);
        assertPasaLaSeguridad(metodo, ruta, MODERADOR);
    }

    @ParameterizedTest(name = "{0} {1}: un token sin roles recibe 403")
    @MethodSource("filasParaAmbosRoles")
    void unTokenSinRolesDeLaAplicacionRecibe403(HttpMethod metodo, String ruta) throws Exception {
        mvc.perform(conToken(metodo, ruta, TokensDePrueba.de("u-1", "offline_access")))
                .andExpect(status().isForbidden());
    }

    @Nested
    class TokenAusenteOInvalido {

        @Test
        void sinToken401() throws Exception {
            mvc.perform(request(HttpMethod.GET, "/api/publicaciones"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(401))
                    .andExpect(jsonPath("$.detail").value(RespuestasSeguridad.DETALLE_401));
        }

        @Test
        void firmaAlteradaParaDarseRolModerador401() throws Exception {
            String alterado = TokensDePrueba.autorQueSeDaRolModerador("u-1");

            mvc.perform(conToken(HttpMethod.GET, "/api/test-comunicacion/autor/a-1", alterado))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.detail").value(RespuestasSeguridad.DETALLE_401));
        }

        @Test
        void tokenVencido401() throws Exception {
            mvc.perform(conToken(HttpMethod.GET, "/api/publicaciones", TokensDePrueba.vencido("u-1", AUTOR)))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void tokenDeOtroEmisor401() throws Exception {
            mvc.perform(conToken(HttpMethod.GET, "/api/publicaciones", TokensDePrueba.deOtroEmisor("u-1", AUTOR)))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void textoQueNoEsUnJwt401() throws Exception {
            mvc.perform(conToken(HttpMethod.GET, "/api/publicaciones", "no-es-un-token"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void elCuerpoDel401NoExplicaPorQueFalloElToken() throws Exception {
            String cuerpo = mvc.perform(conToken(HttpMethod.GET, "/api/publicaciones",
                            TokensDePrueba.vencido("u-1", AUTOR)))
                    .andReturn().getResponse().getContentAsString();

            assertThat(cuerpo).doesNotContainIgnoringCase("expired").doesNotContainIgnoringCase("vencid");
        }
    }

    private void assertPasaLaSeguridad(HttpMethod metodo, String ruta, String rol) throws Exception {
        int estado;
        try {
            estado = mvc.perform(conToken(metodo, ruta, TokensDePrueba.de("u-1", rol)))
                    .andReturn().getResponse().getStatus();
        } catch (ServletException errorDelControlador) {
            // El controlador se ejecutó y falló por su cuenta (p. ej. el de prueba de CACM-1 no
            // encuentra RabbitMQ ni moderacion-service): la seguridad ya lo había dejado pasar.
            return;
        }
        assertThat(estado)
                .as("%s %s con rol %s no debe ser rechazado por la seguridad", metodo, ruta, rol)
                .isNotIn(401, 403);
    }

    private static MockHttpServletRequestBuilder conToken(HttpMethod metodo, String ruta, String token) {
        return request(metodo, ruta)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}");
    }
}
