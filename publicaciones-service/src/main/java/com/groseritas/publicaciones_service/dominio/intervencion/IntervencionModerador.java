package com.groseritas.publicaciones_service.dominio.intervencion;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Constancia de que un moderador editó o borró una publicación ajena (HU-22): quién, cuándo,
 * sobre qué publicación y por qué.
 *
 * Guarda el id de la publicación como columna simple, sin relación JPA ni clave foránea, para que
 * el registro de un borrado siga existiendo cuando la publicación ya no.
 */
@Entity
@Table(name = "intervenciones_moderador")
public class IntervencionModerador {

    public static final int LARGO_MAXIMO_JUSTIFICACION = 1000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "publicacion_id", nullable = false)
    private Long publicacionId;

    @Column(name = "moderador_id", nullable = false)
    private String moderadorId;

    @Enumerated(EnumType.STRING)
    @Column(name = "accion", nullable = false, length = 20)
    private AccionModerador accion;

    @Column(name = "justificacion", nullable = false, length = LARGO_MAXIMO_JUSTIFICACION)
    private String justificacion;

    @Column(name = "fecha", nullable = false)
    private LocalDateTime fecha;

    protected IntervencionModerador() {
        // Requerido por JPA
    }

    private IntervencionModerador(long publicacionId, String moderadorId, AccionModerador accion,
            String justificacion) {
        if (justificacion == null || justificacion.isBlank()) {
            throw new JustificacionVaciaException();
        }
        String limpia = justificacion.strip();
        if (limpia.length() > LARGO_MAXIMO_JUSTIFICACION) {
            throw new JustificacionDemasiadoLargaException();
        }
        if (moderadorId == null || moderadorId.isBlank() || accion == null) {
            throw new IllegalArgumentException("El moderador y la acción son obligatorios.");
        }
        this.publicacionId = publicacionId;
        this.moderadorId = moderadorId.strip();
        this.accion = accion;
        this.justificacion = limpia;
        this.fecha = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
    }

    /**
     * @throws JustificacionVaciaException si la justificación está vacía o solo tiene espacios (400)
     * @throws JustificacionDemasiadoLargaException si pasa de {@value #LARGO_MAXIMO_JUSTIFICACION}
     *         caracteres (400)
     */
    public static IntervencionModerador registrar(long publicacionId, String moderadorId,
            AccionModerador accion, String justificacion) {
        return new IntervencionModerador(publicacionId, moderadorId, accion, justificacion);
    }

    public Long getId() {
        return id;
    }

    public Long getPublicacionId() {
        return publicacionId;
    }

    public String getModeradorId() {
        return moderadorId;
    }

    public AccionModerador getAccion() {
        return accion;
    }

    public String getJustificacion() {
        return justificacion;
    }

    public LocalDateTime getFecha() {
        return fecha;
    }
}
