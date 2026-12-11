package com.groseritas.moderacion_service.aplicacion;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.groseritas.moderacion_service.dominio.resolucion.PaginaRegistro;
import com.groseritas.moderacion_service.dominio.resolucion.Resolucion;
import com.groseritas.moderacion_service.infraestructura.persistencia.DecisionEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.RegistroDecisionRepositorio;

/**
 * Consulta del registro de decisiones (HU-20, RF-10): qué se decidió, quién, por qué, cuándo y
 * sobre qué caso, de la más reciente a la más antigua.
 *
 * Solo lee. El registro lo escribe HU-17 y nadie lo modifica: este servicio no tiene, ni
 * necesita, una forma de editar o borrar una decisión.
 */
@Service
public class RegistroDecisionesService {

    /** Lo más reciente primero; el id desempata dos decisiones del mismo instante. */
    static final Sort MAS_RECIENTES_PRIMERO = Sort.by(Sort.Order.desc("fecha"), Sort.Order.desc("id"));

    private final RegistroDecisionRepositorio registro;

    public RegistroDecisionesService(RegistroDecisionRepositorio registro) {
        this.registro = registro;
    }

    /** @throws com.groseritas.moderacion_service.dominio.resolucion.ParametroPaginaInvalidoException 400 */
    @Transactional(readOnly = true)
    public Registro consultar(Integer pagina, Integer tamano) {
        PaginaRegistro pedida = PaginaRegistro.de(pagina, tamano);
        Page<DecisionEntidad> resultado = registro.findAll(
                PageRequest.of(pedida.numero(), pedida.tamano(), MAS_RECIENTES_PRIMERO));
        List<Entrada> entradas = resultado.getContent().stream()
                .map(fila -> new Entrada(fila.getId(), fila.getPublicacionId(), fila.getAutorId(), fila.aDominio()))
                .toList();
        return new Registro(entradas, pedida.numero(), pedida.tamano(), resultado.getTotalElements());
    }

    /** Una fila del registro: la decisión con la publicación y el autor del caso. */
    public record Entrada(Long id, Long publicacionId, String autorId, Resolucion resolucion) {
    }

    /** Una página del registro y cuántas decisiones hay en total. */
    public record Registro(List<Entrada> entradas, int pagina, int tamano, long total) {

        public boolean hayMas() {
            return (long) (pagina + 1) * tamano < total;
        }
    }
}
