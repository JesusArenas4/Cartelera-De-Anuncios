package com.groseritas.moderacion_service.infraestructura.persistencia;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Hace el registro de decisiones de solo inserción también en la base de datos (RF-10).
 *
 * En PostgreSQL instala un trigger que rechaza UPDATE, DELETE y TRUNCATE sobre
 * {@code registro_decision}: ni la aplicación ni alguien con una consola SQL puede reescribir una
 * decisión. Corre al arrancar, después de que Hibernate crea las tablas, y es idempotente.
 *
 * En H2 (perfil de pruebas) no hace nada: H2 solo admite triggers escritos en Java. Allí la
 * protección la dan la entidad inmutable y el repositorio sin métodos de escritura; el trigger se
 * prueba contra un PostgreSQL real en {@code ProteccionRegistroDecisionesIT}.
 */
@Component
public class ProteccionRegistroDecisiones implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ProteccionRegistroDecisiones.class);

    static final List<String> SENTENCIAS_POSTGRES = List.of(
            """
            CREATE OR REPLACE FUNCTION registro_decision_solo_insercion() RETURNS trigger AS $$
            BEGIN
                RAISE EXCEPTION 'registro_decision es de solo inserción: % no está permitido', TG_OP;
            END;
            $$ LANGUAGE plpgsql""",
            """
            CREATE OR REPLACE TRIGGER registro_decision_sin_cambios
                BEFORE UPDATE OR DELETE ON registro_decision
                FOR EACH ROW EXECUTE FUNCTION registro_decision_solo_insercion()""",
            """
            CREATE OR REPLACE TRIGGER registro_decision_sin_truncate
                BEFORE TRUNCATE ON registro_decision
                FOR EACH STATEMENT EXECUTE FUNCTION registro_decision_solo_insercion()""",
            // Hibernate crea la columna con un CHECK de las decisiones que existían ese día y con
            // ddl-auto=update no lo actualiza: en una base creada en HU-17, OCULTAR_PUBLICACION (HU-18)
            // fallaría al insertarse. Los valores válidos ya los garantiza el enum Decision.
            "ALTER TABLE registro_decision DROP CONSTRAINT IF EXISTS registro_decision_decision_check");

    private final JdbcTemplate jdbc;

    public ProteccionRegistroDecisiones(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        proteger();
    }

    /** @return {@code true} si instaló el trigger (la base es PostgreSQL) */
    public boolean proteger() {
        String motor = jdbc.execute((ConnectionCallback<String>) c -> c.getMetaData().getDatabaseProductName());
        if (!"PostgreSQL".equalsIgnoreCase(motor)) {
            log.info("Registro de decisiones sin trigger en {}: solo PostgreSQL lo instala", motor);
            return false;
        }
        SENTENCIAS_POSTGRES.forEach(jdbc::execute);
        log.info("Registro de decisiones protegido: UPDATE, DELETE y TRUNCATE rechazados por trigger");
        return true;
    }
}
