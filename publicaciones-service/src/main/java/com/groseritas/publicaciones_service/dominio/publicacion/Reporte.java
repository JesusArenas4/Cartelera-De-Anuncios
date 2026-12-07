package com.groseritas.publicaciones_service.dominio.publicacion;

import java.util.UUID;

/**
 * Reporte de un autor sobre una publicación ajena (HU-07, RF-05).
 *
 * Aquí viven las reglas del reporte: la publicación tiene que estar guardada, quien reporta tiene
 * que ser otra persona y el motivo no puede venir vacío ni pasar de {@link #MOTIVO_MAXIMO}
 * caracteres. Sin Spring ni mensajería (RQ-02): se prueba con JUnit sin levantar nada.
 */
public final class Reporte {

    public static final int MOTIVO_MAXIMO = 500;

    private final Long publicacionId;
    private final String autorPublicacionId;
    private final String textoPublicacion;
    private final UUID reportanteId;
    private final String motivo;

    private Reporte(Long publicacionId, String autorPublicacionId, String textoPublicacion, UUID reportanteId,
            String motivo) {
        this.publicacionId = publicacionId;
        this.autorPublicacionId = autorPublicacionId;
        this.textoPublicacion = textoPublicacion;
        this.reportanteId = reportanteId;
        this.motivo = motivo;
    }

    /**
     * @throws ReporteSobrePropiaException si {@code reportanteId} es el autor de la publicación
     * @throws IllegalArgumentException    si falta la publicación guardada, el reportante o el motivo
     */
    public static Reporte de(Publicacion publicacion, UUID reportanteId, String motivo) {
        if (publicacion == null || publicacion.getId() == null) {
            throw new IllegalArgumentException("Solo se puede reportar una publicación guardada.");
        }
        if (reportanteId == null) {
            throw new IllegalArgumentException("El reportante es obligatorio.");
        }
        if (motivo == null || motivo.isBlank()) {
            throw new IllegalArgumentException("El motivo del reporte no puede estar vacío.");
        }
        String motivoLimpio = motivo.strip();
        if (motivoLimpio.length() > MOTIVO_MAXIMO) {
            throw new IllegalArgumentException(
                    "El motivo del reporte no puede pasar de " + MOTIVO_MAXIMO + " caracteres.");
        }
        if (publicacion.getAutorId().equals(reportanteId)) {
            throw new ReporteSobrePropiaException();
        }
        return new Reporte(
                publicacion.getId(),
                publicacion.getAutorId().toString(),
                publicacion.getTitulo() + "\n" + publicacion.getCuerpo(),
                reportanteId,
                motivoLimpio);
    }

    public Long publicacionId() {
        return publicacionId;
    }

    public String autorPublicacionId() {
        return autorPublicacionId;
    }

    /** Título y cuerpo en un solo texto, igual que lo evalúa el marcado automático (HU-14). */
    public String textoPublicacion() {
        return textoPublicacion;
    }

    public UUID reportanteId() {
        return reportanteId;
    }

    public String motivo() {
        return motivo;
    }
}
