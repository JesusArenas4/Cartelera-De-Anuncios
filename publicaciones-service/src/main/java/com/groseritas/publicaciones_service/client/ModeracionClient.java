package com.groseritas.publicaciones_service.client;

import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.groseritas.publicaciones_service.dominio.restriccion.ModeracionNoDisponibleException;
import com.groseritas.publicaciones_service.seguridad.UsuarioActual;

/**
 * Llamada síncrona a moderacion-service (RF-02).
 *
 * <ul>
 *   <li>Identidad: reenvía el token del usuario que está publicando. moderacion-service valida
 *       ese mismo token y comprueba que el autor consulte solo su restricción.</li>
 *   <li>Timeout corto (2 s por defecto, {@code moderacion.service.timeout}) para conectar y para
 *       leer: un servicio colgado no deja colgado al autor.</li>
 *   <li>Fail-closed: cualquier fallo (timeout, conexión rechazada, 4xx, 5xx, cuerpo vacío) termina
 *       en {@link ModeracionNoDisponibleException}, y la publicación se rechaza.</li>
 * </ul>
 */
@Component
public class ModeracionClient {

    private static final Logger log = LoggerFactory.getLogger(ModeracionClient.class);

    private final RestClient restClient;
    private final UsuarioActual usuarioActual;

    @Autowired
    public ModeracionClient(@Value("${moderacion.service.url}") String moderacionUrl,
            @Value("${moderacion.service.timeout:2s}") Duration timeout,
            UsuarioActual usuarioActual) {
        this(RestClient.builder().baseUrl(moderacionUrl).requestFactory(fabricaConTimeout(timeout)),
                usuarioActual);
    }

    /** Para las pruebas: reciben el builder para atarle un servidor simulado. */
    ModeracionClient(RestClient.Builder builder, UsuarioActual usuarioActual) {
        this.restClient = builder.build();
        this.usuarioActual = usuarioActual;
    }

    public RestriccionVigente restriccionVigente(String autorId) {
        RestriccionVigente respuesta;
        try {
            respuesta = restClient.get()
                    .uri("/api/restricciones/autores/{autorId}/vigente", autorId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + usuarioActual.token())
                    .retrieve()
                    .body(RestriccionVigente.class);
        } catch (RestClientException error) {
            log.warn("moderacion-service no resolvió la restricción del autor {}: {}", autorId, error.toString());
            throw new ModeracionNoDisponibleException(error);
        }
        if (respuesta == null) {
            log.warn("moderacion-service respondió sin cuerpo a la restricción del autor {}", autorId);
            throw new ModeracionNoDisponibleException(null);
        }
        return respuesta;
    }

    static ClientHttpRequestFactory fabricaConTimeout(Duration timeout) {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(timeout);
        fabrica.setReadTimeout(timeout);
        return fabrica;
    }
}
