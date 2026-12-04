package com.groseritas.publicaciones_service.dominio.comentario;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Un comentario sobre una publicación (HU-12). Un solo nivel: no responde a otro comentario.
 *
 * Guarda el id de la publicación como columna simple y no como {@code @ManyToOne}: listar los
 * comentarios (HU-13) nunca necesita cargar la publicación de cada uno, así que no hay forma de
 * caer en N+1 (RQ-03).
 */
@Entity
@Table(name = "comentarios")
public class Comentario {

    public static final int LARGO_MAXIMO = 1000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "publicacion_id", nullable = false)
    private Long publicacionId;

    @Column(name = "autor_id", nullable = false)
    private UUID autorId;

    @Column(name = "texto", nullable = false, length = LARGO_MAXIMO)
    private String texto;

    @Column(name = "fecha_creacion", nullable = false)
    private LocalDateTime fechaCreacion;

    protected Comentario() {
        // Requerido por JPA
    }

    private Comentario(long publicacionId, UUID autorId, String texto) {
        if (texto == null || texto.isBlank()) {
            throw new ComentarioVacioException();
        }
        String limpio = texto.strip();
        if (limpio.length() > LARGO_MAXIMO) {
            throw new ComentarioDemasiadoLargoException();
        }
        if (autorId == null) {
            throw new IllegalArgumentException("El autor del comentario es obligatorio.");
        }
        this.publicacionId = publicacionId;
        this.autorId = autorId;
        this.texto = limpio;
        // Microsegundos, como PostgreSQL: la fecha viaja en el cursor de HU-13.
        this.fechaCreacion = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
    }

    /**
     * @throws ComentarioVacioException si el texto está vacío o solo tiene espacios (400)
     * @throws ComentarioDemasiadoLargoException si pasa de {@value #LARGO_MAXIMO} caracteres (400)
     */
    public static Comentario crear(long publicacionId, UUID autorId, String texto) {
        return new Comentario(publicacionId, autorId, texto);
    }

    public Long getId() {
        return id;
    }

    public Long getPublicacionId() {
        return publicacionId;
    }

    public UUID getAutorId() {
        return autorId;
    }

    public String getTexto() {
        return texto;
    }

    public LocalDateTime getFechaCreacion() {
        return fechaCreacion;
    }
}
