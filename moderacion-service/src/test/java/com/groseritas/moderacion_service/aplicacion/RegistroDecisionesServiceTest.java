package com.groseritas.moderacion_service.aplicacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import com.groseritas.moderacion_service.dominio.caso.Evidencia;
import com.groseritas.moderacion_service.dominio.resolucion.Decision;
import com.groseritas.moderacion_service.dominio.resolucion.ParametroPaginaInvalidoException;
import com.groseritas.moderacion_service.dominio.resolucion.Resolucion;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.DecisionEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.RegistroDecisionRepositorio;

@ExtendWith(MockitoExtension.class)
class RegistroDecisionesServiceTest {

    static final Instant FECHA = Instant.parse("2026-12-10T15:00:00Z");

    @Mock
    private RegistroDecisionRepositorio registro;

    @Test
    void consultaLaPaginaPedidaDeLaMasRecienteALaMasAntigua() {
        DecisionEntidad fila = fila(1L, 7L, "mod-1", "Uso literal");
        when(registro.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(fila), PageRequest.of(1, 2), 5));

        var resultado = new RegistroDecisionesService(registro).consultar(1, 2);

        ArgumentCaptor<Pageable> pedida = ArgumentCaptor.forClass(Pageable.class);
        verify(registro).findAll(pedida.capture());
        assertThat(pedida.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pedida.getValue().getPageSize()).isEqualTo(2);
        assertThat(pedida.getValue().getSort()).isEqualTo(RegistroDecisionesService.MAS_RECIENTES_PRIMERO);

        assertThat(resultado.total()).isEqualTo(5);
        assertThat(resultado.hayMas()).isTrue();
        assertThat(resultado.entradas()).singleElement().satisfies(entrada -> {
            assertThat(entrada.id()).isEqualTo(1L);
            assertThat(entrada.publicacionId()).isEqualTo(100L);
            assertThat(entrada.autorId()).isEqualTo("autor-1");
            assertThat(entrada.resolucion())
                    .isEqualTo(new Resolucion(7L, Decision.SIN_ACCION, "mod-1", "Uso literal", FECHA));
        });
    }

    @Test
    void sinParametrosPideLaPrimeraPaginaDeVeinte() {
        when(registro.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        var resultado = new RegistroDecisionesService(registro).consultar(null, null);

        assertThat(resultado.pagina()).isZero();
        assertThat(resultado.tamano()).isEqualTo(20);
        assertThat(resultado.hayMas()).isFalse();
    }

    @Test
    void unaPaginaInvalidaNoConsultaLaBase() {
        assertThatThrownBy(() -> new RegistroDecisionesService(registro).consultar(-1, 20))
                .isInstanceOf(ParametroPaginaInvalidoException.class);
        verifyNoInteractions(registro);
    }

    static DecisionEntidad fila(long id, long casoId, String moderador, String justificacion) {
        CasoEntidad caso = CasoEntidad.marcado(100L, "autor-1", "Es una estafa",
                List.of(new Evidencia("R-001", "estafa", "fraude", 7, 13)), FECHA.minusSeconds(60));
        DecisionEntidad fila = DecisionEntidad.de(
                new Resolucion(casoId, Decision.SIN_ACCION, moderador, justificacion, FECHA), caso);
        ReflectionTestUtils.setField(fila, "id", id);
        return fila;
    }
}
