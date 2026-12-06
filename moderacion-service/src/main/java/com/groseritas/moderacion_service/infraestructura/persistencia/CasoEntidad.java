package com.groseritas.moderacion_service.infraestructura.persistencia;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.groseritas.moderacion_service.dominio.caso.EstadoCaso;
import com.groseritas.moderacion_service.dominio.caso.Evidencia;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * Caso de moderación: una publicación que un moderador tiene que revisar.
 *
 * Guarda una copia del texto evaluado (snapshot), así la cola y la evidencia no dependen de
 * publicaciones-service ni cambian si el autor edita después. HU-14 crea los casos que señalan
 * las reglas; HU-15 agrega los reportes y la cola, y HU-17 la resolución (por eso {@code version}).
 */
@Entity
@Table(name = "caso", indexes = @Index(name = "ix_caso_estado_creado", columnList = "estado, creado_en"))
public class CasoEntidad {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "publicacion_id", nullable = false, updatable = false)
    private Long publicacionId;

    @Column(name = "autor_id", nullable = false, updatable = false, length = 64)
    private String autorId;

    @Column(name = "texto", nullable = false, updatable = false, columnDefinition = "TEXT")
    private String texto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoCaso estado;

    @Column(name = "creado_en", nullable = false, updatable = false)
    private Instant creadoEn;

    @Version
    private long version;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "caso_evidencia", joinColumns = @JoinColumn(name = "caso_id"))
    @OrderColumn(name = "orden")
    private List<EvidenciaEmbebida> evidencias = new ArrayList<>();

    protected CasoEntidad() {
    }

    /** Caso pendiente señalado por el motor de marcado, con su evidencia. */
    public static CasoEntidad marcado(Long publicacionId, String autorId, String texto, List<Evidencia> evidencias,
            Instant creadoEn) {
        if (evidencias == null || evidencias.isEmpty()) {
            throw new IllegalArgumentException("Un caso marcado necesita al menos una evidencia");
        }
        CasoEntidad caso = new CasoEntidad();
        caso.publicacionId = publicacionId;
        caso.autorId = autorId;
        caso.texto = texto;
        caso.estado = EstadoCaso.PENDIENTE;
        caso.creadoEn = creadoEn;
        evidencias.stream().map(EvidenciaEmbebida::desde).forEach(caso.evidencias::add);
        return caso;
    }

    public Long getId() {
        return id;
    }

    public Long getPublicacionId() {
        return publicacionId;
    }

    public String getAutorId() {
        return autorId;
    }

    public String getTexto() {
        return texto;
    }

    public EstadoCaso getEstado() {
        return estado;
    }

    public Instant getCreadoEn() {
        return creadoEn;
    }

    public List<Evidencia> getEvidencias() {
        return evidencias.stream().map(EvidenciaEmbebida::aDominio).toList();
    }
}
