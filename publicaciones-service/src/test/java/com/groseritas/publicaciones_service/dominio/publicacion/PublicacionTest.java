package com.groseritas.publicaciones_service.dominio.publicacion;

import com.groseritas.publicaciones_service.dominio.error.ErrorDominio;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PublicacionTest {

    @Test
    void creaPublicacionValidaConEstadoVisibleYFecha() {
        UUID autorId = UUID.randomUUID();
        Publicacion pub = Publicacion.crear("  Tutoría de cálculo  ", "  Nos vemos en biblioteca  ", Categoria.ACADEMICO, autorId);

        assertNull(pub.getId());
        assertEquals("Tutoría de cálculo", pub.getTitulo());
        assertEquals("Nos vemos en biblioteca", pub.getCuerpo());
        assertEquals(Categoria.ACADEMICO, pub.getCategoria());
        assertEquals(autorId, pub.getAutorId());
        assertEquals(EstadoPublicacion.VISIBLE, pub.getEstado());
        assertNotNull(pub.getFechaCreacion());
    }

    @Test
    void rechazaTituloVacioONulo() {
        UUID autorId = UUID.randomUUID();
        assertThrows(IllegalArgumentException.class, () -> Publicacion.crear("   ", "Cuerpo", Categoria.GENERAL, autorId));
        assertThrows(IllegalArgumentException.class, () -> Publicacion.crear(null, "Cuerpo", Categoria.GENERAL, autorId));
    }

    @Test
    void rechazaCuerpoVacioONulo() {
        UUID autorId = UUID.randomUUID();
        assertThrows(IllegalArgumentException.class, () -> Publicacion.crear("Título", "  ", Categoria.GENERAL, autorId));
        assertThrows(IllegalArgumentException.class, () -> Publicacion.crear("Título", null, Categoria.GENERAL, autorId));
    }

    @Test
    void rechazaCategoriaOAutorNulos() {
        UUID autorId = UUID.randomUUID();
        assertThrows(IllegalArgumentException.class, () -> Publicacion.crear("Título", "Cuerpo", null, autorId));
        assertThrows(IllegalArgumentException.class, () -> Publicacion.crear("Título", "Cuerpo", Categoria.EVENTOS, null));
    }

    @Test
    void resuelveCategoriaIgnorandoMayusculasYEspacios() {
        assertEquals(Categoria.COMPRA_VENTA, Categoria.desdeTexto(" compra_venta "));
        assertEquals(Categoria.SERVICIOS, Categoria.desdeTexto("Servicios"));
    }

    @Test
    void lanzaCategoriaInexistenteExceptionComoDatoInvalido() {
        CategoriaInexistenteException ex = assertThrows(
                CategoriaInexistenteException.class,
                () -> Categoria.desdeTexto("DEPORTES")
        );
        assertEquals(ErrorDominio.Tipo.DATO_INVALIDO, ex.tipo());
        assertTrue(ex.getMessage().contains("DEPORTES"));

        assertThrows(CategoriaInexistenteException.class, () -> Categoria.desdeTexto(" "));
        assertThrows(CategoriaInexistenteException.class, () -> Categoria.desdeTexto(null));
    }

    @Test
    void esDeSuAutorSegunElSubDelToken() {
        UUID autorId = UUID.randomUUID();
        Publicacion pub = Publicacion.crear("Título", "Cuerpo", Categoria.GENERAL, autorId);

        assertTrue(pub.esDe(autorId.toString()));
        assertTrue(pub.esDe(autorId.toString().toUpperCase()));
        assertTrue(pub.esDe(" " + autorId + " "));
    }

    @Test
    void noEsDeOtroUsuarioNiDeNadie() {
        Publicacion pub = Publicacion.crear("Título", "Cuerpo", Categoria.GENERAL, UUID.randomUUID());

        assertFalse(pub.esDe(UUID.randomUUID().toString()));
        assertFalse(pub.esDe("no-es-un-uuid"));
        assertFalse(pub.esDe(""));
        assertFalse(pub.esDe(null));
    }
}
