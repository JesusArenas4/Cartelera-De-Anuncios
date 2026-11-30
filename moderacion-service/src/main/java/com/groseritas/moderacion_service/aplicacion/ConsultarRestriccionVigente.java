package com.groseritas.moderacion_service.aplicacion;

import java.time.Clock;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.groseritas.moderacion_service.dominio.restriccion.Restriccion;
import com.groseritas.moderacion_service.infraestructura.persistencia.RestriccionEntidad;
import com.groseritas.moderacion_service.infraestructura.persistencia.RestriccionRepositorio;

/** ¿Tiene este autor una restricción vigente ahora? (RF-02, HU-06) */
@Service
public class ConsultarRestriccionVigente {

    private final RestriccionRepositorio repositorio;
    private final Clock reloj;

    public ConsultarRestriccionVigente(RestriccionRepositorio repositorio, Clock reloj) {
        this.repositorio = repositorio;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public Optional<Restriccion> de(String autorId) {
        var ahora = reloj.instant();
        var candidatas = repositorio.findByAutorIdAndFinAfter(autorId, ahora).stream()
                .map(RestriccionEntidad::aDominio)
                .toList();
        return Restriccion.vigenteQueTerminaMasTarde(candidatas, ahora);
    }
}
