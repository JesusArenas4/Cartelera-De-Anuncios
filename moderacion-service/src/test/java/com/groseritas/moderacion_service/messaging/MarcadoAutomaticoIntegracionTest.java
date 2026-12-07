package com.groseritas.moderacion_service.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import com.groseritas.moderacion_service.dominio.caso.EstadoCaso;
import com.groseritas.moderacion_service.dominio.caso.Evidencia;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoRepositorio;
import com.groseritas.moderacion_service.infraestructura.persistencia.EventoProcesadoRepositorio;
import com.groseritas.moderacion_service.infraestructura.persistencia.ReglaMarcadoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.ReglaMarcadoRepositorio;
import com.groseritas.moderacion_service.seguridad.TokensDePrueba;

/**
 * HU-14 de punta a punta dentro de moderacion-service, con H2 y las reglas iniciales: el evento
 * entra por el consumidor (como lo entregaría RabbitMQ) y se comprueba lo que queda guardado.
 */
@SpringBootTest
@Import(TokensDePrueba.Decodificador.class)
class MarcadoAutomaticoIntegracionTest {

    @Autowired
    private ConsumidorPublicacionCreada consumidor;
    @Autowired
    private CasoRepositorio casos;
    @Autowired
    private EventoProcesadoRepositorio eventos;
    @Autowired
    private ReglaMarcadoRepositorio reglas;

    @BeforeEach
    void limpiar() {
        casos.deleteAll();
        // En lote: EventoProcesadoEntidad siempre se declara nueva y delete() la ignoraría.
        eventos.deleteAllInBatch();
    }

    @Test
    void lasReglasInicialesQuedanCargadas() {
        assertThat(reglas.findByActivaTrue()).hasSizeGreaterThanOrEqualTo(8);
    }

    @Test
    void unaPublicacionConUnTerminoEntraMarcadaConElTerminoYSuPosicion() {
        consumidor.recibir(evento(100L, "Celular barato", "No es estafa, lo juro"));

        assertThat(casos.findByPublicacionId(100L)).singleElement().satisfies(caso -> {
            assertThat(caso.getEstado()).isEqualTo(EstadoCaso.PENDIENTE);
            assertThat(caso.getEvidencias()).containsExactly(new Evidencia("R-001", "estafa", "fraude", 21, 27));
            Evidencia evidencia = caso.getEvidencias().get(0);
            assertThat(caso.getTexto().substring(evidencia.inicio(), evidencia.fin())).isEqualTo("estafa");
        });
    }

    @Test
    void sinCoincidenciasNoHayCaso() {
        consumidor.recibir(evento(101L, "Vendo libro", "Cálculo de Stewart, como nuevo"));

        assertThat(casos.findByPublicacionId(101L)).isEmpty();
    }

    @Test
    void elMismoEventoDosVecesDejaUnSoloCaso() {
        consumidor.recibir(evento(102L, "Oferta limitada", "Escríbeme"));
        consumidor.recibir(evento(102L, "Oferta limitada", "Escríbeme"));

        assertThat(casos.findByPublicacionId(102L)).hasSize(1);
    }

    @Test
    void desactivarLaReglaDespuesNoAlteraLaEvidenciaGuardada() {
        consumidor.recibir(evento(103L, "Qué idiota", "el que no compre"));

        var regla = reglas.findById("R-004").orElseThrow();
        regla.desactivar();
        reglas.save(regla);
        try {
            CasoEntidad caso = casos.findByPublicacionId(103L).get(0);
            assertThat(caso.getEvidencias()).containsExactly(new Evidencia("R-004", "idiota", "insulto", 4, 10));
        } finally {
            reglas.save(new ReglaMarcadoEntidad(
                    "R-004", "idiota", "insulto", true));
        }
    }

    @Test
    void unaReglaDesactivadaYaNoMarcaPublicacionesNuevas() {
        var regla = reglas.findById("R-005").orElseThrow();
        regla.desactivar();
        reglas.save(regla);
        try {
            consumidor.recibir(evento(104L, "Imbécil", "texto"));

            assertThat(casos.findByPublicacionId(104L)).isEmpty();
        } finally {
            reglas.save(new ReglaMarcadoEntidad(
                    "R-005", "imbécil", "insulto", true));
        }
    }

    @Test
    void unEventoInvalidoSeRechazaSinGuardarNada() {
        Map<String, Object> payload = evento(105L, "Estafa", "estafa");
        payload.remove("autorId");

        assertThatThrownBy(() -> consumidor.recibir(payload)).isInstanceOf(AmqpRejectAndDontRequeueException.class);
        assertThat(casos.findByPublicacionId(105L)).isEmpty();
        assertThat(eventos.count()).isZero();
    }

    private static Map<String, Object> evento(long id, String titulo, String cuerpo) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("publicacionId", id);
        payload.put("autorId", "autor-1");
        payload.put("titulo", titulo);
        payload.put("cuerpo", cuerpo);
        payload.put("fechaCreacion", "2026-12-06T10:00");
        return payload;
    }
}
