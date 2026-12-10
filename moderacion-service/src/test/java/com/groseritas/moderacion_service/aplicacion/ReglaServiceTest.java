package com.groseritas.moderacion_service.aplicacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.groseritas.moderacion_service.dominio.error.ErrorDominio;
import com.groseritas.moderacion_service.dominio.marcado.ReglaDuplicadaException;
import com.groseritas.moderacion_service.dominio.marcado.ReglaMarcado;
import com.groseritas.moderacion_service.dominio.marcado.ReglaNoEncontradaException;
import com.groseritas.moderacion_service.infraestructura.persistencia.ReglaMarcadoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.ReglaMarcadoRepositorio;

@ExtendWith(MockitoExtension.class)
class ReglaServiceTest {

    @Mock
    private ReglaMarcadoRepositorio reglas;

    private ReglaService servicio() {
        return new ReglaService(reglas, () -> "R-NUEVA");
    }

    @Test
    void listaTodasLasReglasActivasEInactivasEnElOrdenDelRepositorio() {
        when(reglas.findAllByOrderByIdAsc()).thenReturn(List.of(
                new ReglaMarcadoEntidad("R-001", "estafa", "fraude", true),
                new ReglaMarcadoEntidad("R-002", "idiota", "insulto", false)));

        assertThat(servicio().listar())
                .extracting(ReglaMarcado::id, ReglaMarcado::termino, ReglaMarcado::categoriaSenal, ReglaMarcado::activa)
                .containsExactly(
                        tuple("R-001", "estafa", "fraude", true),
                        tuple("R-002", "idiota", "insulto", false));
    }

    @Test
    void agregaUnaReglaActivaConElTerminoNormalizadoYLaCategoriaEnMinusculas() {
        when(reglas.findByActivaTrue()).thenReturn(List.of());

        ReglaMarcado nueva = servicio().agregar("  Pago   Por ADELANTADO ", " Fraude ");

        assertThat(nueva).isEqualTo(new ReglaMarcado("R-NUEVA", "pago por adelantado", "fraude", true));
        ArgumentCaptor<ReglaMarcadoEntidad> guardada = ArgumentCaptor.forClass(ReglaMarcadoEntidad.class);
        verify(reglas).save(guardada.capture());
        assertThat(guardada.getValue().aDominio()).isEqualTo(nueva);
    }

    @ParameterizedTest(name = "''{0}'' choca con la regla activa ''dinero fácil''")
    @ValueSource(strings = {"dinero fácil", "DINERO FACIL", "  dinero   fácil  "})
    void unTerminoQueYaTieneUnaReglaActivaEsDuplicado(String termino) {
        when(reglas.findByActivaTrue()).thenReturn(List.of(
                new ReglaMarcadoEntidad("R-002", "dinero fácil", "fraude", true)));

        assertThatThrownBy(() -> servicio().agregar(termino, "spam"))
                .isInstanceOf(ReglaDuplicadaException.class)
                .hasMessage("Ya existe una regla activa con el término «dinero facil»")
                .extracting(e -> ((ErrorDominio) e).tipo())
                .isEqualTo(ErrorDominio.Tipo.CONFLICTO);
        verify(reglas, never()).save(any());
    }

    @Test
    void unTerminoQueSoloTieneUnaReglaDesactivadaSePuedeAgregarDeNuevo() {
        // findByActivaTrue no devuelve la regla desactivada, así que no hay choque.
        when(reglas.findByActivaTrue()).thenReturn(List.of(
                new ReglaMarcadoEntidad("R-001", "estafa", "fraude", true)));

        ReglaMarcado nueva = servicio().agregar("idiota", "insulto");

        assertThat(nueva.id()).isEqualTo("R-NUEVA");
        assertThat(nueva.activa()).isTrue();
    }

    @Test
    void unaPalabraQueSoloContieneElTerminoDeOtraReglaNoEsDuplicada() {
        when(reglas.findByActivaTrue()).thenReturn(List.of(
                new ReglaMarcadoEntidad("R-001", "estafa", "fraude", true)));

        assertThat(servicio().agregar("estafador", "fraude").termino()).isEqualTo("estafador");
    }

    @Test
    void desactivaLaReglaSinBorrarla() {
        ReglaMarcadoEntidad entidad = new ReglaMarcadoEntidad("R-004", "idiota", "insulto", true);
        when(reglas.findById("R-004")).thenReturn(Optional.of(entidad));

        ReglaMarcado desactivada = servicio().desactivar("R-004");

        assertThat(desactivada).isEqualTo(new ReglaMarcado("R-004", "idiota", "insulto", false));
        assertThat(entidad.aDominio().activa()).isFalse();
        verify(reglas, never()).delete(any());
    }

    @Test
    void desactivarUnaReglaYaDesactivadaNoFalla() {
        when(reglas.findById("R-004")).thenReturn(Optional.of(
                new ReglaMarcadoEntidad("R-004", "idiota", "insulto", false)));

        assertThat(servicio().desactivar("R-004").activa()).isFalse();
    }

    @Test
    void desactivarUnaReglaInexistenteLanzaReglaNoEncontrada() {
        when(reglas.findById("R-999")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio().desactivar("R-999"))
                .isInstanceOf(ReglaNoEncontradaException.class)
                .hasMessage("No existe la regla R-999")
                .extracting(e -> ((ErrorDominio) e).tipo())
                .isEqualTo(ErrorDominio.Tipo.NO_ENCONTRADO);
    }

    @Test
    void elIdGeneradoEsCortoYCabeEnLaColumna() {
        String id = ReglaService.nuevoId();

        assertThat(id).matches("R-[0-9A-F]{8}").hasSizeLessThanOrEqualTo(20);
        assertThat(ReglaService.nuevoId()).isNotEqualTo(id);
    }
}
