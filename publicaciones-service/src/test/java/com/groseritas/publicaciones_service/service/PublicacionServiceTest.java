package com.groseritas.publicaciones_service.service;

import com.groseritas.publicaciones_service.aplicacion.VerificadorRestriccion;
import com.groseritas.publicaciones_service.dominio.publicacion.Categoria;
import com.groseritas.publicaciones_service.dominio.publicacion.CategoriaInexistenteException;
import com.groseritas.publicaciones_service.dominio.publicacion.EstadoPublicacion;
import com.groseritas.publicaciones_service.dominio.publicacion.Publicacion;
import com.groseritas.publicaciones_service.dominio.restriccion.AutorRestringidoException;
import com.groseritas.publicaciones_service.dto.CrearPublicacionRequest;
import com.groseritas.publicaciones_service.dto.PublicacionResponse;
import com.groseritas.publicaciones_service.event.PublicacionCreadaEvent;
import com.groseritas.publicaciones_service.messaging.PublicacionEventPublisher;
import com.groseritas.publicaciones_service.repository.PublicacionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.UUID;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PublicacionServiceTest {

    @Mock
    private PublicacionRepository publicacionRepository;

    @Mock
    private VerificadorRestriccion verificadorRestriccion;

    @Mock
    private PublicacionEventPublisher eventos;

    @Mock
    private AlmacenImagenesService almacenImagenes;

    @Mock
    private IntervencionModeradorService intervenciones;

    @InjectMocks
    private PublicacionService publicacionService;

    @Test
    void crearGuardaPublicacionConAutorDelToken() {
        UUID autorId = UUID.randomUUID();
        CrearPublicacionRequest request = new CrearPublicacionRequest(
                "Vendo calculadora",
                "Casio fx-991 en buen estado",
                "compra_venta"
        );

        when(publicacionRepository.save(any(Publicacion.class))).thenAnswer(inv -> inv.getArgument(0));

        PublicacionResponse response = publicacionService.crear(request, autorId);

        ArgumentCaptor<Publicacion> captor = ArgumentCaptor.forClass(Publicacion.class);
        verify(publicacionRepository).save(captor.capture());

        Publicacion guardada = captor.getValue();
        assertEquals(autorId, guardada.getAutorId());
        assertEquals(Categoria.COMPRA_VENTA, guardada.getCategoria());
        assertEquals(EstadoPublicacion.VISIBLE, guardada.getEstado());
        assertEquals("Vendo calculadora", response.titulo());
        assertEquals(autorId, response.autorId());
    }

    @Test
    void crearConCategoriaInexistenteNoGuardaYLanzaExcepcion() {
        UUID autorId = UUID.randomUUID();
        CrearPublicacionRequest request = new CrearPublicacionRequest(
                "Título válido",
                "Cuerpo válido",
                "NO_EXISTE"
        );

        assertThrows(CategoriaInexistenteException.class, () -> publicacionService.crear(request, autorId));
        verify(publicacionRepository, never()).save(any());
        // La categoría se valida antes de consultar a moderacion-service.
        verifyNoInteractions(verificadorRestriccion);
    }

    @Test
    void crearDeAutorRestringidoNoGuarda() {
        CrearPublicacionRequest request = new CrearPublicacionRequest("Título", "Cuerpo", "GENERAL");
        doThrow(new AutorRestringidoException("Spam", Instant.now().plusSeconds(3600)))
                .when(verificadorRestriccion).exigirQuePuedaPublicar();

        assertThrows(AutorRestringidoException.class, () -> publicacionService.crear(request, UUID.randomUUID()));
        verify(publicacionRepository, never()).save(any());
    }

    @Test
    void crearEmitePublicacionCreadaYLaPublicacionSigueVisible() {
        UUID autorId = UUID.randomUUID();
        CrearPublicacionRequest request = new CrearPublicacionRequest("Oferta", "Esto no es una estafa", "GENERAL");
        when(publicacionRepository.save(any(Publicacion.class))).thenAnswer(inv -> inv.getArgument(0));

        PublicacionResponse response = publicacionService.crear(request, autorId);

        ArgumentCaptor<PublicacionCreadaEvent> evento = ArgumentCaptor.forClass(PublicacionCreadaEvent.class);
        verify(eventos).publicarPublicacionCreada(evento.capture());
        assertEquals(autorId.toString(), evento.getValue().autorId());
        assertEquals("Oferta", evento.getValue().titulo());
        assertEquals("Esto no es una estafa", evento.getValue().cuerpo());
        // El marcado señala, no sanciona: crear no cambia la visibilidad (RF-06).
        assertEquals(EstadoPublicacion.VISIBLE.name(), String.valueOf(response.estado()));
    }

    @Test
    void crearDeAutorRestringidoNoEmiteEvento() {
        CrearPublicacionRequest request = new CrearPublicacionRequest("Título", "Cuerpo", "GENERAL");
        doThrow(new AutorRestringidoException("Spam", Instant.now().plusSeconds(3600)))
                .when(verificadorRestriccion).exigirQuePuedaPublicar();

        assertThrows(AutorRestringidoException.class, () -> publicacionService.crear(request, UUID.randomUUID()));
        verifyNoInteractions(eventos);
    }

    @Test
    void siFallaAlGuardarEnBdLimpiaLasImagenesSubidasEnS3() {
        UUID autorId = UUID.randomUUID();
        CrearPublicacionRequest request = new CrearPublicacionRequest("Título", "Cuerpo", "GENERAL");
        List<String> claves = List.of("publicaciones/uuid-1.jpg");

        when(almacenImagenes.subirImagenes(any())).thenReturn(claves);
        when(publicacionRepository.save(any(Publicacion.class))).thenThrow(new RuntimeException("Error BD"));

        assertThrows(RuntimeException.class, () -> publicacionService.crear(request, List.of(), autorId));
        verify(almacenImagenes).eliminarSilenciosamente(claves);
    }

}
