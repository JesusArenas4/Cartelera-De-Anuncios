package com.groseritas.publicaciones_service.client;

import com.groseritas.publicaciones_service.dto.RestriccionResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class ModeracionClient {

    private final RestClient restClient;

    public ModeracionClient(@Value("${moderacion.service.url}") String moderacionUrl) {
        this.restClient = RestClient.builder()
                .baseUrl(moderacionUrl)
                .build();
    }

    public RestriccionResponse consultarRestriccion(String autorId) {
        return restClient.get()
                .uri("/api/restricciones/autor/{autorId}", autorId)
                .retrieve()
                .body(RestriccionResponse.class);
    }
}