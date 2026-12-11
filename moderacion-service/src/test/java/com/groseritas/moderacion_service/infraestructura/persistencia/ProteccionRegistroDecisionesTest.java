package com.groseritas.moderacion_service.infraestructura.persistencia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;

class ProteccionRegistroDecisionesTest {

    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final ProteccionRegistroDecisiones proteccion = new ProteccionRegistroDecisiones(jdbc);

    @Test
    void enPostgresInstalaLosTriggers() {
        when(jdbc.execute(any(ConnectionCallback.class))).thenReturn("PostgreSQL");

        assertThat(proteccion.proteger()).isTrue();
        ProteccionRegistroDecisiones.SENTENCIAS_POSTGRES.forEach(sql -> verify(jdbc).execute(sql));
    }

    @Test
    void enH2NoHaceNada() {
        when(jdbc.execute(any(ConnectionCallback.class))).thenReturn("H2");

        assertThat(proteccion.proteger()).isFalse();
        verify(jdbc, never()).execute(anyString());
    }

    @Test
    void losTriggersCubrenUpdateDeleteYTruncate() {
        String sql = String.join("\n", ProteccionRegistroDecisiones.SENTENCIAS_POSTGRES);

        assertThat(sql).contains("BEFORE UPDATE OR DELETE ON registro_decision", "BEFORE TRUNCATE ON registro_decision");
    }

    @Test
    void elRepositorioNoOfreceMetodosParaModificarNiBorrar() {
        assertThat(Arrays.stream(RegistroDecisionRepositorio.class.getMethods()).map(Method::getName))
                .noneMatch(nombre -> nombre.startsWith("delete") || nombre.startsWith("update")
                        || nombre.startsWith("remove"));
    }
}
