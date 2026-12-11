package com.groseritas.moderacion_service.infraestructura.persistencia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

/**
 * El registro de decisiones es de solo inserción también en la base (RF-10), contra el mismo
 * PostgreSQL 15 del compose (Testcontainers). Sin Docker la clase se omite; en CI corre siempre.
 */
class ProteccionRegistroDecisionesIT {

    @SuppressWarnings("resource")
    static final GenericContainer<?> POSTGRES = new GenericContainer<>(DockerImageName.parse("postgres:15-alpine"))
            .withEnv("POSTGRES_DB", "moderacion_db")
            .withEnv("POSTGRES_USER", "postgres")
            .withEnv("POSTGRES_PASSWORD", "postgres")
            .withExposedPorts(5432)
            .waitingFor(Wait.forLogMessage(".*database system is ready to accept connections.*", 2));

    static JdbcTemplate jdbc;

    @BeforeAll
    static void arrancar() {
        assumeTrue(DockerClientFactory.instance().isDockerAvailable(), "Esta prueba necesita Docker");
        POSTGRES.start();
        String url = "jdbc:postgresql://" + POSTGRES.getHost() + ":" + POSTGRES.getMappedPort(5432) + "/moderacion_db";
        jdbc = new JdbcTemplate(new DriverManagerDataSource(url, "postgres", "postgres"));
        // La misma forma que genera Hibernate para DecisionEntidad.
        jdbc.execute("""
                CREATE TABLE registro_decision (
                    id BIGSERIAL PRIMARY KEY,
                    caso_id BIGINT NOT NULL,
                    publicacion_id BIGINT NOT NULL,
                    autor_id VARCHAR(64) NOT NULL,
                    decision VARCHAR(30) NOT NULL CHECK (decision IN ('SIN_ACCION')),
                    moderador_id VARCHAR(64) NOT NULL,
                    justificacion TEXT NOT NULL,
                    fecha TIMESTAMP(6) WITH TIME ZONE NOT NULL)""");
        // Dos veces: al reiniciar el servicio se vuelve a ejecutar y no debe fallar.
        assertThat(new ProteccionRegistroDecisiones(jdbc).proteger()).isTrue();
        assertThat(new ProteccionRegistroDecisiones(jdbc).proteger()).isTrue();
        jdbc.update("""
                INSERT INTO registro_decision (caso_id, publicacion_id, autor_id, decision, moderador_id,
                    justificacion, fecha) VALUES (1, 100, 'autor-1', 'SIN_ACCION', 'mod-1', 'Uso literal', now())""");
    }

    @AfterAll
    static void detener() {
        if (POSTGRES.isRunning()) {
            POSTGRES.stop();
        }
    }

    @Test
    void insertarSigueFuncionando() {
        jdbc.update("""
                INSERT INTO registro_decision (caso_id, publicacion_id, autor_id, decision, moderador_id,
                    justificacion, fecha) VALUES (2, 101, 'autor-2', 'SIN_ACCION', 'mod-1', 'Otra', now())""");

        assertThat(jdbc.queryForObject("SELECT count(*) FROM registro_decision WHERE caso_id = 2", Long.class))
                .isEqualTo(1L);
    }

    /** La tabla nació con el CHECK de HU-17, que solo conocía SIN_ACCION. */
    @Test
    void unaDecisionAgregadaDespuesSePuedeInsertar() {
        jdbc.update("""
                INSERT INTO registro_decision (caso_id, publicacion_id, autor_id, decision, moderador_id,
                    justificacion, fecha) VALUES (3, 102, 'autor-3', 'OCULTAR_PUBLICACION', 'mod-1', 'Estafa', now())""");

        assertThat(jdbc.queryForObject("SELECT count(*) FROM registro_decision WHERE caso_id = 3", Long.class))
                .isEqualTo(1L);
    }

    @Test
    void unUpdateEsRechazado() {
        assertThatThrownBy(() -> jdbc.update("UPDATE registro_decision SET justificacion = 'cambiada' WHERE caso_id = 1"))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("solo inserción");
        assertThat(jdbc.queryForObject("SELECT justificacion FROM registro_decision WHERE caso_id = 1", String.class))
                .isEqualTo("Uso literal");
    }

    @Test
    void unDeleteEsRechazado() {
        assertThatThrownBy(() -> jdbc.update("DELETE FROM registro_decision WHERE caso_id = 1"))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("solo inserción");
    }

    @Test
    void unTruncateEsRechazado() {
        assertThatThrownBy(() -> jdbc.execute("TRUNCATE registro_decision"))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("solo inserción");
    }
}
