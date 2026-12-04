package com.groseritas.publicaciones_service.dominio.publicacion;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Entity
@Table(name = "publicaciones")
public class Publicacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "titulo", nullable = false, length = 150)
    private String titulo;

    @Column(name = "cuerpo", nullable = false, columnDefinition = "TEXT")
    private String cuerpo;

    @Enumerated(EnumType.STRING)
    @Column(name = "categoria", nullable = false, length = 50)
    private Categoria categoria;

    @Column(name = "autor_id", nullable = false)
    private UUID autorId;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private EstadoPublicacion estado;

    @Column(name = "fecha_creacion", nullable = false)
    private LocalDateTime fechaCreacion;

    protected Publicacion() {
        // Requerido por JPA
    }

    private Publicacion(String titulo, String cuerpo, Categoria categoria, UUID autorId) {
        validarCampos(titulo, cuerpo, categoria);
        if (autorId == null) {
            throw new IllegalArgumentException("El autor de la publicación es obligatorio.");
        }

        this.titulo = titulo.strip();
        this.cuerpo = cuerpo.strip();
        this.categoria = categoria;
        this.autorId = autorId;
        this.estado = EstadoPublicacion.VISIBLE;
        // PostgreSQL guarda microsegundos: con más precisión, la fecha que viaja en el cursor de la
        // cartelera (HU-04) no sería igual a la guardada y se podrían repetir publicaciones.
        this.fechaCreacion = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
    }

    public static Publicacion crear(String titulo, String cuerpo, Categoria categoria, UUID autorId) {
        return new Publicacion(titulo, cuerpo, categoria, autorId);
    }

    public void editar(String nuevoTitulo, String nuevoCuerpo, Categoria nuevaCategoria) {
        validarCampos(nuevoTitulo, nuevoCuerpo, nuevaCategoria);
        this.titulo = nuevoTitulo.strip();
        this.cuerpo = nuevoCuerpo.strip();
        this.categoria = nuevaCategoria;
    }

    public boolean perteneceA(UUID usuarioId) {
        return usuarioId != null && this.autorId.equals(usuarioId);
    }

    private static void validarCampos(String titulo, String cuerpo, Categoria categoria) {
        if (titulo == null || titulo.isBlank()) {
            throw new IllegalArgumentException("El título de la publicación no puede estar vacío.");
        }
        if (cuerpo == null || cuerpo.isBlank()) {
            throw new IllegalArgumentException("El cuerpo de la publicación no puede estar vacío.");
        }
        if (categoria == null) {
            throw new IllegalArgumentException("La categoría es obligatoria.");
        }
    }

    /**
     * ¿La escribió este usuario? Compara con el {@code sub} del token, nunca con un id que venga
     * en la petición (RQ-01).
     */
    public boolean esDe(String sub) {
        return sub != null && autorId.toString().equalsIgnoreCase(sub.strip());
    }

    public Long getId() {
        return id;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getCuerpo() {
        return cuerpo;
    }

    public Categoria getCategoria() {
        return categoria;
    }

    public UUID getAutorId() {
        return autorId;
    }

    public EstadoPublicacion getEstado() {
        return estado;
    }

    public LocalDateTime getFechaCreacion() {
        return fechaCreacion;
    }
}