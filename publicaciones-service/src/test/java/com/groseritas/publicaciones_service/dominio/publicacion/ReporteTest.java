package com.groseritas.publicaciones_service.dominio.publicacion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;

/** Reglas del reporte (HU-07), sin Spring ni broker: la publicación se arma en memoria. */
class ReporteTest {

    private static final UUID AUTOR = UUID.randomUUID();
    private static final UUID REPORTANTE = UUID.randomUUID();

    private static Publicacion publicacionGuardada(long id, UUID autor) {
        Publicacion publicacion = Publicacion.crear("Monitor en venta", "Poco uso", Categoria.COMPRA_VENTA, autor);
        ReflectionTestUtils.setField(publicacion, "id", id);
        return publicacion;
    }

    @Test
    @DisplayName("un autor distinto reporta con motivo: el reporte conserva publicación, autor y quién reportó")
    void reporteValidoDeOtroAutor() {
        Reporte reporte = Reporte.de(publicacionGuardada(7L, AUTOR), REPORTANTE, "Es spam");

        assertThat(reporte.publicacionId()).isEqualTo(7L);
        assertThat(reporte.autorPublicacionId()).isEqualTo(AUTOR.toString());
        assertThat(reporte.reportanteId()).isEqualTo(REPORTANTE);
        assertThat(reporte.motivo()).isEqualTo("Es spam");
    }

    @Test
    @DisplayName("el texto copiado es título + salto de línea + cuerpo, igual que el marcado automático")
    void copiaElTextoComoLoEvaluaElMarcado() {
        Reporte reporte = Reporte.de(publicacionGuardada(7L, AUTOR), REPORTANTE, "Es spam");

        assertThat(reporte.textoPublicacion()).isEqualTo("Monitor en venta\nPoco uso");
    }

    @Test
    @DisplayName("reportar la propia publicación lanza ReporteSobrePropiaException, que es un 400")
    void reportarLaPropiaEsUnaExcepcionPropiaDe400() {
        Publicacion propia = publicacionGuardada(7L, AUTOR);

        assertThatThrownBy(() -> Reporte.de(propia, AUTOR, "Quiero reportarme"))
                .isInstanceOf(ReporteSobrePropiaException.class)
                .hasMessage("No puede reportar su propia publicación.")
                .extracting(error -> ((ErrorDominio) error).tipo())
                .isEqualTo(ErrorDominio.Tipo.DATO_INVALIDO);
    }

    @Test
    @DisplayName("el motivo se recorta: no queda con espacios alrededor")
    void recortaElMotivo() {
        Reporte reporte = Reporte.de(publicacionGuardada(7L, AUTOR), REPORTANTE, "   Es spam \n");

        assertThat(reporte.motivo()).isEqualTo("Es spam");
    }

    @Test
    @DisplayName("un motivo de exactamente 500 caracteres se acepta")
    void aceptaElMotivoEnElLimite() {
        String limite = "a".repeat(Reporte.MOTIVO_MAXIMO);

        assertThat(Reporte.de(publicacionGuardada(7L, AUTOR), REPORTANTE, limite).motivo()).hasSize(500);
    }

    @Test
    @DisplayName("un motivo de 501 caracteres se rechaza")
    void rechazaElMotivoQueSePasaDelLimite() {
        Publicacion publicacion = publicacionGuardada(7L, AUTOR);
        String largo = "a".repeat(Reporte.MOTIVO_MAXIMO + 1);

        assertThatThrownBy(() -> Reporte.de(publicacion, REPORTANTE, largo))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("500");
    }

    @Test
    @DisplayName("un motivo nulo, vacío o en blanco se rechaza")
    void rechazaElMotivoVacio() {
        Publicacion publicacion = publicacionGuardada(7L, AUTOR);

        assertThatThrownBy(() -> Reporte.de(publicacion, REPORTANTE, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Reporte.de(publicacion, REPORTANTE, ""))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Reporte.de(publicacion, REPORTANTE, "   "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("sin reportante no hay reporte")
    void rechazaUnReportanteNulo() {
        Publicacion publicacion = publicacionGuardada(7L, AUTOR);

        assertThatThrownBy(() -> Reporte.de(publicacion, null, "Es spam"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("una publicación sin guardar (sin id) o nula no se puede reportar")
    void rechazaUnaPublicacionSinGuardar() {
        Publicacion sinId = Publicacion.crear("Título", "Cuerpo", Categoria.GENERAL, AUTOR);

        assertThatThrownBy(() -> Reporte.de(sinId, REPORTANTE, "Es spam"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Reporte.de(null, REPORTANTE, "Es spam"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
