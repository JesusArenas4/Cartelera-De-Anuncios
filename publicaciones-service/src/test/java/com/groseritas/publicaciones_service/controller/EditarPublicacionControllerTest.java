package com.groseritas.publicaciones_service.controller;

import com.groseritas.publicaciones_service.dominio.publicacion.Categoria;
import com.groseritas.publicaciones_service.dominio.publicacion.Publicacion;
import com.groseritas.publicaciones_service.repository.PublicacionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EditarPublicacionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PublicacionRepository publicacionRepository;

    private static RequestPostProcessor autor(UUID sub) {
        return jwt().jwt(token -> token.subject(sub.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_autor"));
    }

    @BeforeEach
    void limpiar() {
        publicacionRepository.deleteAll();
    }

    @Test
    @DisplayName("PUT /api/publicaciones/{id} responde 200 y actualiza título, cuerpo y categoría del autor")
    void autorEditaSuPublicacionResponde200() throws Exception {
        UUID autorId = UUID.randomUUID();
        Publicacion guardada = publicacionRepository.save(
                Publicacion.crear("Título original", "Cuerpo original", Categoria.GENERAL, autorId)
        );

        String body = """
                {
                  "titulo": "Título actualizado",
                  "cuerpo": "Cuerpo actualizado con más detalles",
                  "categoria": "ACADEMICO"
                }
                """;

        mockMvc.perform(put("/api/publicaciones/{id}", guardada.getId())
                        .with(autor(autorId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(guardada.getId()))
                .andExpect(jsonPath("$.titulo").value("Título actualizado"))
                .andExpect(jsonPath("$.cuerpo").value("Cuerpo actualizado con más detalles"))
                .andExpect(jsonPath("$.categoria").value("ACADEMICO"))
                .andExpect(jsonPath("$.autorId").value(autorId.toString()));

        Publicacion enBd = publicacionRepository.findById(guardada.getId()).orElseThrow();
        assertThat(enBd.getTitulo()).isEqualTo("Título actualizado");
        assertThat(enBd.getCuerpo()).isEqualTo("Cuerpo actualizado con más detalles");
        assertThat(enBd.getCategoria()).isEqualTo(Categoria.ACADEMICO);
    }

    @Test
    @DisplayName("PUT /api/publicaciones/{id} de publicación ajena responde 403 aunque el cuerpo traiga otro autorId")
    void editarPublicacionAjenaResponde403() throws Exception {
        UUID duenoReal = UUID.randomUUID();
        UUID otroUsuario = UUID.randomUUID();
        Publicacion guardada = publicacionRepository.save(
                Publicacion.crear("Anuncio del dueño", "Contenido intacto", Categoria.EVENTOS, duenoReal)
        );

        String body = """
                {
                  "titulo": "Intento de modificación ajena",
                  "cuerpo": "Cuerpo alterado",
                  "categoria": "SERVICIOS",
                  "autorId": "%s"
                }
                """.formatted(duenoReal);

        mockMvc.perform(put("/api/publicaciones/{id}", guardada.getId())
                        .with(autor(otroUsuario))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403));

        Publicacion enBd = publicacionRepository.findById(guardada.getId()).orElseThrow();
        assertThat(enBd.getTitulo()).isEqualTo("Anuncio del dueño");
    }

    @Test
    @DisplayName("PUT /api/publicaciones/{id} con datos inválidos responde 400 en formato ProblemDetail")
    void datosInvalidosResponden400() throws Exception {
        UUID autorId = UUID.randomUUID();
        Publicacion guardada = publicacionRepository.save(
                Publicacion.crear("Título válido", "Cuerpo válido", Categoria.GENERAL, autorId)
        );

        String bodyTituloVacio = """
                {
                  "titulo": "   ",
                  "cuerpo": "Cuerpo válido",
                  "categoria": "GENERAL"
                }
                """;

        mockMvc.perform(put("/api/publicaciones/{id}", guardada.getId())
                        .with(autor(autorId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyTituloVacio))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.campos[0].campo").value("titulo"));

        String bodyCategoriaInexistente = """
                {
                  "titulo": "Título válido",
                  "cuerpo": "Cuerpo válido",
                  "categoria": "CATEGORIA_FALSA"
                }
                """;

        mockMvc.perform(put("/api/publicaciones/{id}", guardada.getId())
                        .with(autor(autorId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyCategoriaInexistente))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("PUT /api/publicaciones/{id} inexistente responde 404 en formato ProblemDetail")
    void publicacionInexistenteResponde404() throws Exception {
        String body = """
                {
                  "titulo": "Título válido",
                  "cuerpo": "Cuerpo válido",
                  "categoria": "GENERAL"
                }
                """;

        mockMvc.perform(put("/api/publicaciones/{id}", 99999L)
                        .with(autor(UUID.randomUUID()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404));
    }
}