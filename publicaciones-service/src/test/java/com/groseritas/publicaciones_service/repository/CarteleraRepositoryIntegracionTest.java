package com.groseritas.publicaciones_service.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.groseritas.publicaciones_service.dominio.cartelera.Cursor;
import com.groseritas.publicaciones_service.dominio.publicacion.Categoria;
import com.groseritas.publicaciones_service.dominio.publicacion.EstadoPublicacion;
import com.groseritas.publicaciones_service.dominio.publicacion.Publicacion;
import com.groseritas.publicaciones_service.soporte.PublicacionesDePrueba;

/**
 * Prueba de integración de la consulta por cursor contra la base (H2 con las migraciones de
 * Flyway). Se llama *IntegracionTest y no *IT porque el pom no tiene failsafe y las *IT no corren.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CarteleraRepositoryIntegracionTest {

    private static final LocalDateTime BASE = LocalDateTime.of(2026, 12, 1, 8, 0);

    @Autowired
    private CarteleraRepository repositorio;

    @Autowired
    private JdbcTemplate jdbc;

    private PublicacionesDePrueba datos;

    @BeforeEach
    void preparar() {
        datos = new PublicacionesDePrueba(jdbc);
        datos.borrarTodo();
    }

    @Test
    void recorre200PublicacionesEnPaginasDe20SinRepetirNiSaltarseNinguna() {
        // 50 fechas distintas con 4 publicaciones cada una: el id tiene que desempatar.
        Set<Long> visibles = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            visibles.add(datos.visible("Anuncio " + i, BASE.plusMinutes(i / 4)));
        }
        // Ocultas intercaladas entre las visibles, con las mismas fechas.
        for (int i = 0; i < 30; i++) {
            datos.oculta("Oculta " + i, BASE.plusMinutes(i));
        }

        List<Publicacion> recorridas = new ArrayList<>();
        Optional<Cursor> cursor = Optional.empty();
        int paginas = 0;
        while (true) {
            List<Publicacion> pagina = repositorio.pagina(Optional.empty(), Optional.empty(), cursor, 20);
            if (pagina.isEmpty()) {
                break;
            }
            paginas++;
            assertThat(pagina).hasSize(20);
            recorridas.addAll(pagina);
            Publicacion ultima = pagina.get(pagina.size() - 1);
            cursor = Optional.of(new Cursor(ultima.getFechaCreacion(), ultima.getId()));
        }

        assertThat(paginas).isEqualTo(10);
        assertThat(recorridas).extracting(Publicacion::getId).doesNotHaveDuplicates()
                .containsExactlyInAnyOrderElementsOf(visibles);
        assertThat(recorridas).extracting(Publicacion::getEstado).containsOnly(EstadoPublicacion.VISIBLE);
        assertThat(recorridas).isSortedAccordingTo(
                Comparator.comparing(Publicacion::getFechaCreacion).thenComparing(Publicacion::getId).reversed());
    }

    @Test
    void laPrimeraPaginaEmpiezaPorLaMasNueva() {
        datos.visible("Vieja", BASE);
        long nueva = datos.visible("Nueva", BASE.plusDays(1));
        datos.oculta("Oculta más nueva todavía", BASE.plusDays(2));

        List<Publicacion> pagina = repositorio.pagina(Optional.empty(), Optional.empty(), Optional.empty(), 20);

        assertThat(pagina).extracting(Publicacion::getId).first().isEqualTo(nueva);
        assertThat(pagina).hasSize(2);
    }

    @Test
    void combinaElCursorConLosFiltros() {
        UUID ana = UUID.randomUUID();
        for (int i = 0; i < 12; i++) {
            datos.insertar("Evento de Ana " + i, "EVENTOS", ana, "VISIBLE", BASE.plusMinutes(i));
            datos.insertar("Venta de Ana " + i, "COMPRA_VENTA", ana, "VISIBLE", BASE.plusMinutes(i));
            datos.insertar("Evento de otro " + i, "EVENTOS", UUID.randomUUID(), "VISIBLE", BASE.plusMinutes(i));
        }

        List<Publicacion> primera = repositorio.pagina(Optional.of(Categoria.EVENTOS), Optional.of(ana),
                Optional.empty(), 5);
        Publicacion ultima = primera.get(4);
        List<Publicacion> resto = repositorio.pagina(Optional.of(Categoria.EVENTOS), Optional.of(ana),
                Optional.of(new Cursor(ultima.getFechaCreacion(), ultima.getId())), 50);

        assertThat(primera).hasSize(5);
        assertThat(resto).hasSize(7);
        assertThat(primera).extracting(Publicacion::getTitulo).allMatch(t -> t.startsWith("Evento de Ana"));
        assertThat(resto).extracting(Publicacion::getTitulo).allMatch(t -> t.startsWith("Evento de Ana"));
    }
}
