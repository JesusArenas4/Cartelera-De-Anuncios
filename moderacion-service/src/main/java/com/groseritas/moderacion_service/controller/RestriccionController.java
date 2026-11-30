package com.groseritas.moderacion_service.controller;

import com.groseritas.moderacion_service.dto.RestriccionResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/restricciones")
public class RestriccionController {

    @GetMapping("/autor/{autorId}")
    public ResponseEntity<RestriccionResponse> comprobarRestriccion(@PathVariable String autorId) {
        // Simulación para validar ambos escenarios en la US-01
        if ("autor-bloqueado".equalsIgnoreCase(autorId)) {
            return ResponseEntity.ok(new RestriccionResponse(
                    true,
                    "Incumplimiento reiterado de normas de convivencia",
                    LocalDateTime.now().plusDays(7)
            ));
        }

        return ResponseEntity.ok(new RestriccionResponse(false, null, null));
    }
}