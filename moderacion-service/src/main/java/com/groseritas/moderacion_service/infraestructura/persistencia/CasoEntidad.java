package com.groseritas.moderacion_service.infraestructura.persistencia;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.groseritas.moderacion_service.dominio.caso.Caso;
import com.groseritas.moderacion_service.dominio.caso.CasoYaResueltoException;
import com.groseritas.moderacion_service.dominio.caso.EstadoCaso;
import com.groseritas.moderacion_service.dominio.caso.Evidencia;
import com.groseritas.moderacion_service.dominio.caso.Reporte;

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
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

/**
 * Caso de moderación: una publicación que un moderador tiene que revisar.
 *
 * Guarda una copia del texto evaluado (snapshot), así la cola y la evidencia no dependen de
 * publicaciones-service ni cambian si el autor edita después. HU-14 crea los casos que señalan
 * las reglas; HU-07 crea o actualiza el caso con los reportes de los autores (un caso pendiente por
 * publicación); HU-15 agrega la cola, y HU-17 la resolución (por eso {@code version}).
 *
 * Un caso puede tener evidencias (lo señaló una regla), reportes (lo reportó un autor) o ambos.
 * Los reportes guardan quién reportó para auditar; solo el detalle del caso, que ve únicamente el
 * moderador, lo expone (HU-16, RQ-01).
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

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "caso_reporte", joinColumns = @JoinColumn(name = "caso_id"),
            uniqueConstraints = @UniqueConstraint(name = "uq_caso_reporte_reportante",
                    columnNames = { "caso_id", "reportante_id" }))
    @OrderColumn(name = "orden")
    private List<ReporteEmbebido> reportes = new ArrayList<>();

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

    /** Caso pendiente que abre el primer reporte de un autor sobre una publicación (HU-07). */
    public static CasoEntidad reportado(Long publicacionId, String autorId, String texto, Reporte primerReporte,
            Instant creadoEn) {
        if (primerReporte == null) {
            throw new IllegalArgumentException("Un caso reportado necesita su primer reporte");
        }
        CasoEntidad caso = new CasoEntidad();
        caso.publicacionId = publicacionId;
        caso.autorId = autorId;
        caso.texto = texto;
        caso.estado = EstadoCaso.PENDIENTE;
        caso.creadoEn = creadoEn;
        caso.reportes.add(ReporteEmbebido.desde(primerReporte));
        return caso;
    }

    /**
     * Suma el reporte de otro autor al caso.
     *
     * @return {@code false} si esa misma persona ya había reportado este caso: no se cuenta dos veces
     */
    public boolean agregarReporte(Reporte reporte) {
        if (reportes.stream().anyMatch(existente -> existente.esDe(reporte.reportanteId()))) {
            return false;
        }
        reportes.add(ReporteEmbebido.desde(reporte));
        return true;
    }

    /**
     * Saca el caso de la cola al resolverlo (HU-17). La regla de que solo se resuelve un caso
     * pendiente vive en {@link com.groseritas.moderacion_service.dominio.resolucion.Resolucion};
     * aquí se repite para que la entidad nunca pase de RESUELTO a RESUELTO. Si otro moderador lo
     * resolvió entre la lectura y la escritura, {@code version} hace fallar el UPDATE.
     */
    public void marcarResuelto() {
        if (estado != EstadoCaso.PENDIENTE) {
            throw new CasoYaResueltoException(id);
        }
        estado = EstadoCaso.RESUELTO;
    }

    /** El caso con sus reportes y evidencias, como lo leen la cola (HU-15) y el detalle (HU-16). */
    public Caso aDominio() {
        return new Caso(id, publicacionId, autorId, texto, estado, creadoEn, getEvidencias(), getReportes());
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

    public List<Reporte> getReportes() {
        return reportes.stream().map(ReporteEmbebido::aDominio).toList();
    }
}
