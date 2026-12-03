package com.groseritas.publicaciones_service.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.groseritas.publicaciones_service.dominio.restriccion.ModeracionNoDisponibleException;
import com.groseritas.publicaciones_service.seguridad.UsuarioActual;
import com.sun.net.httpserver.HttpServer;

class ClienteModeracionTest {

    private static final String URL = "http://moderacion/api/restricciones/autores/autor-1/vigente";

    private final UsuarioActual usuarioActual = mock(UsuarioActual.class);
    private MockRestServiceServer servidor;
    private ModeracionClient cliente;

    @BeforeEach
    void preparar() {
        when(usuarioActual.token()).thenReturn("token-del-autor");
        RestClient.Builder builder = RestClient.builder().baseUrl("http://moderacion");
        servidor = MockRestServiceServer.bindTo(builder).build();
        cliente = new ModeracionClient(builder, usuarioActual);
    }

    @Test
    void reenviaElTokenDelAutorYLeeLaRestriccion() {
        servidor.expect(requestTo(URL))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer token-del-autor"))
                .andRespond(withSuccess("""
                        {"restringido":true,"motivo":"Spam","fin":"2026-12-02T12:00:00Z"}""",
                        MediaType.APPLICATION_JSON));

        RestriccionVigente restriccion = cliente.restriccionVigente("autor-1");

        assertThat(restriccion).isEqualTo(
                new RestriccionVigente(true, "Spam", Instant.parse("2026-12-02T12:00:00Z")));
        servidor.verify();
    }

    @Test
    void sinRestriccion() {
        servidor.expect(requestTo(URL)).andRespond(withSuccess("""
                {"restringido":false,"motivo":null,"fin":null}""", MediaType.APPLICATION_JSON));

        assertThat(cliente.restriccionVigente("autor-1").restringido()).isFalse();
    }

    @Test
    void siSeAgotaElTiempoRechaza() {
        servidor.expect(requestTo(URL)).andRespond(withException(new SocketTimeoutException("Read timed out")));

        assertThatThrownBy(() -> cliente.restriccionVigente("autor-1"))
                .isInstanceOf(ModeracionNoDisponibleException.class);
    }

    @Test
    void siModeracionFallaRechaza() {
        servidor.expect(requestTo(URL)).andRespond(withServerError());

        assertThatThrownBy(() -> cliente.restriccionVigente("autor-1"))
                .isInstanceOf(ModeracionNoDisponibleException.class);
    }

    @Test
    void siModeracionNoAceptaElTokenTambienRechaza() {
        servidor.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> cliente.restriccionVigente("autor-1"))
                .isInstanceOf(ModeracionNoDisponibleException.class);
    }

    @Test
    void siRespondeSinCuerpoRechaza() {
        servidor.expect(requestTo(URL)).andRespond(withSuccess());

        assertThatThrownBy(() -> cliente.restriccionVigente("autor-1"))
                .isInstanceOf(ModeracionNoDisponibleException.class);
    }

    /**
     * Con un servidor HTTP de verdad que tarda más que el timeout: comprueba que la fábrica que usa
     * el cliente en producción corta la espera, y no solo que se maneje la excepción.
     */
    @Test
    void elTimeoutConfiguradoCortaUnaRespuestaLenta() throws IOException {
        HttpServer lento = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        lento.createContext("/", intercambio -> {
            try {
                Thread.sleep(1_500);
                byte[] cuerpo = "{\"restringido\":false}".getBytes(StandardCharsets.UTF_8);
                intercambio.sendResponseHeaders(200, cuerpo.length);
                try (OutputStream salida = intercambio.getResponseBody()) {
                    salida.write(cuerpo);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (IOException conexionCerrada) {
                // El cliente ya se fue por timeout.
            }
        });
        lento.start();
        try {
            String url = "http://127.0.0.1:" + lento.getAddress().getPort();
            ModeracionClient conTimeout = new ModeracionClient(url, Duration.ofMillis(300), usuarioActual);

            long inicio = System.nanoTime();
            assertThatThrownBy(() -> conTimeout.restriccionVigente("autor-1"))
                    .isInstanceOf(ModeracionNoDisponibleException.class);
            assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofSeconds(1));
        } finally {
            lento.stop(0);
        }
    }

    @Test
    void siNadieEscuchaEnElPuertoRechaza() throws IOException {
        int puertoLibre;
        try (var socket = new java.net.ServerSocket(0)) {
            puertoLibre = socket.getLocalPort();
        }
        ModeracionClient sinServidor = new ModeracionClient("http://127.0.0.1:" + puertoLibre,
                Duration.ofMillis(300), usuarioActual);

        assertThatThrownBy(() -> sinServidor.restriccionVigente("autor-1"))
                .isInstanceOf(ModeracionNoDisponibleException.class);
    }
}
