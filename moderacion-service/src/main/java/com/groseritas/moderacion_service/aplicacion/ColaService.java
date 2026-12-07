package com.groseritas.moderacion_service.aplicacion;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.groseritas.moderacion_service.dominio.caso.Caso;
import com.groseritas.moderacion_service.dominio.caso.EstadoCaso;
import com.groseritas.moderacion_service.dominio.caso.PaginaCola;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.CasoRepositorio;

/**
 * Cola de casos pendientes (HU-15): del más antiguo al más reciente, para que el moderador atienda
 * primero lo que lleva más tiempo esperando.
 *
 * Lee solo de su propia base: el texto viene copiado en el caso, así que no llama a
 * publicaciones-service (RF-07). Los casos resueltos no aparecen.
 */
@Service
public class ColaService {

    /** Por antigüedad; el id desempata los casos abiertos en el mismo instante. */
    static final Sort POR_ANTIGUEDAD = Sort.by(Sort.Order.asc("creadoEn"), Sort.Order.asc("id"));

    private final CasoRepositorio casos;

    public ColaService(CasoRepositorio casos) {
        this.casos = casos;
    }

    /** @throws com.groseritas.moderacion_service.dominio.caso.FiltroCasoInvalidoException página o tamaño inválidos */
    @Transactional(readOnly = true)
    public Cola pendientes(Integer pagina, Integer tamano) {
        PaginaCola pedida = PaginaCola.de(pagina, tamano);
        Page<CasoEntidad> resultado = casos.findByEstado(EstadoCaso.PENDIENTE,
                PageRequest.of(pedida.numero(), pedida.tamano(), POR_ANTIGUEDAD));
        List<Caso> pendientes = resultado.getContent().stream().map(CasoEntidad::aDominio).toList();
        return new Cola(pendientes, pedida.numero(), pedida.tamano(), resultado.getTotalElements());
    }

    /**
     * Una página de la cola.
     *
     * @param totalPendientes cuántos casos pendientes hay en total; es lo que muestra el contador
     */
    public record Cola(List<Caso> casos, int pagina, int tamano, long totalPendientes) {

        public boolean hayMas() {
            return (long) (pagina + 1) * tamano < totalPendientes;
        }
    }
}
