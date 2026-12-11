package com.groseritas.publicaciones_service.dominio.publicacion;

import jakarta.persistence.*;

import org.hibernate.annotations.DynamicUpdate;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * {@code @DynamicUpdate}: al editar solo se escriben las columnas que cambiaron. Sin eso, un autor que
 * guarda mientras el moderador oculta reescribiría {@code estado = VISIBLE} y la devolvería a la
 * cartelera (HU-18).
 */
@Entity
@DynamicUpdate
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

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "publicacion_imagenes", joinColumns = @JoinColumn(name = "publicacion_id"))
    @OrderColumn(name = "orden")
    @Column(name = "clave_objeto", nullable = false, length = 255)
    private List<String> clavesImagenes = new ArrayList<>();

    protected Publicacion() {
        // Requerido por JPA
    }

    private Publicacion(String titulo, String cuerpo, Categoria categoria, UUID autorId, List<String> clavesImagenes) {
        validarCampos(titulo, cuerpo, categoria);
        if (autorId == null) {
            throw new IllegalArgumentException("El autor de la publicación es obligatorio.");
        }
        List<String> clavesNormalizadas = validarClavesImagenes(clavesImagenes);

        this.titulo = titulo.strip();
        this.cuerpo = cuerpo.strip();
        this.categoria = categoria;
        this.autorId = autorId;
        this.estado = EstadoPublicacion.VISIBLE;
        this.fechaCreacion = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
        this.clavesImagenes = new ArrayList<>(clavesNormalizadas);
    }

    public static Publicacion crear(String titulo, String cuerpo, Categoria categoria, UUID autorId) {
        return new Publicacion(titulo, cuerpo, categoria, autorId, List.of());
    }

    public static Publicacion crear(
            String titulo,
            String cuerpo,
            Categoria categoria,
            UUID autorId,
            List<String> clavesImagenes) {
        return new Publicacion(titulo, cuerpo, categoria, autorId, clavesImagenes);
    }

    /** @throws PublicacionNoEncontradaException si está oculta: para su autor ya no existe (HU-18) */
    public void editar(String nuevoTitulo, String nuevoCuerpo, Categoria nuevaCategoria) {
        if (estado == EstadoPublicacion.OCULTA) {
            throw new PublicacionNoEncontradaException(id);
        }
        validarCampos(nuevoTitulo, nuevoCuerpo, nuevaCategoria);
        this.titulo = nuevoTitulo.strip();
        this.cuerpo = nuevoCuerpo.strip();
        this.categoria = nuevaCategoria;
    }

    /**
     * La retira de la cartelera sin borrarla (HU-18, RF-09). Ocultar una ya oculta no cambia nada.
     *
     * @return {@code true} si estaba visible y quedó oculta; {@code false} si ya lo estaba
     */
    public boolean ocultar() {
        if (estado == EstadoPublicacion.OCULTA) {
            return false;
        }
        estado = EstadoPublicacion.OCULTA;
        return true;
    }

    public boolean perteneceA(UUID usuarioId) {
        return usuarioId != null && this.autorId.equals(usuarioId);
    }

    private static List<String> validarClavesImagenes(List<String> clavesImagenes) {
        if (clavesImagenes == null || clavesImagenes.isEmpty()) {
            return List.of();
        }
        if (clavesImagenes.size() > ValidadorImagen.MAX_IMAGENES) {
            throw new LimiteImagenesException(ValidadorImagen.MAX_IMAGENES);
        }
        List<String> limpias = new ArrayList<>(clavesImagenes.size());
        for (String clave : clavesImagenes) {
            if (clave == null || clave.isBlank()) {
                throw new ImagenInvalidaException("La clave de objeto de la imagen no puede estar vacía.");
            }
            limpias.add(clave.strip());
        }
        return List.copyOf(limpias);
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

    public List<String> getClavesImagenes() {
        return Collections.unmodifiableList(clavesImagenes);
    }
}