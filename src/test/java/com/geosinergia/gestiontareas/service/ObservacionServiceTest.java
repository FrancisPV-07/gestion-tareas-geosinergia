package com.geosinergia.gestiontareas.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import com.geosinergia.gestiontareas.entity.EstadoTarea;
import com.geosinergia.gestiontareas.entity.Observacion;
import com.geosinergia.gestiontareas.entity.Rol;
import com.geosinergia.gestiontareas.entity.Tarea;
import com.geosinergia.gestiontareas.entity.Usuario;
import com.geosinergia.gestiontareas.entity.TipoObservacion;
import com.geosinergia.gestiontareas.repository.ObservacionRepository;
import com.geosinergia.gestiontareas.repository.TareaRepository;
import com.geosinergia.gestiontareas.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class ObservacionServiceTest {

    private static final Long ID = 8L;
    private static final String CORREO = "actor@prueba.test";

    @Mock private TareaService tareaService;
    @Mock private TareaRepository tareaRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private ObservacionRepository observacionRepository;
    @InjectMocks private ObservacionService servicio;

    private Tarea tarea;
    private Usuario actor;

    @BeforeEach
    void preparar() {
        actor = new Usuario();
        actor.setIdUsuario(10L);
        actor.setActivo(true);
        tarea = new Tarea();
        tarea.setResponsable(actor);
        estado("Pendiente");
    }

    private void estado(String nombre) {
        EstadoTarea estado = new EstadoTarea();
        estado.setNombre(nombre);
        estado.setEsFinal(
                "Completada".equals(nombre)
                || "Cancelada".equals(nombre));
        tarea.setEstado(estado);
    }

    private void autenticar(String nombreRol) {
        Rol rol = mock(Rol.class);
        when(rol.getNombre()).thenReturn(nombreRol);
        actor.setRol(rol);
        when(usuarioRepository.findByCorreo(CORREO)).thenReturn(Optional.of(actor));
    }

    private void bloquearTarea() {
        when(tareaRepository.findByIdTareaParaActualizar(ID)).thenReturn(Optional.of(tarea));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Pendiente", "En proceso", "En revisión"})
    void colaboradorRegistraEnEstadosPermitidos(String nombreEstado) {
        autenticar("COLABORADOR");
        estado(nombreEstado);
        bloquearTarea();

        servicio.registrar(ID, "  Observación válida.  ", CORREO);

        ArgumentCaptor<Observacion> captor =
                ArgumentCaptor.forClass(Observacion.class);

        verify(observacionRepository).save(captor.capture());

        assertSame(actor, captor.getValue().getUsuario());
        assertSame(tarea, captor.getValue().getTarea());
        assertEquals("Observación válida.", captor.getValue().getContenido());

        // Validar tipo de observacion
        assertEquals(TipoObservacion.GENERAL,
                captor.getValue().getTipoObservacion());

        assertEquals(nombreEstado, tarea.getEstado().getNombre());

        verify(tareaRepository, never()).save(any());
        verifyNoInteractions(tareaService);
    }

    @Test
    void coordinadorRegistraEnTareaSinResponsable() {
        autenticar("COORDINADOR");
        tarea.setResponsable(null);
        bloquearTarea();

        servicio.registrar(ID, "a".repeat(500), CORREO);

        ArgumentCaptor<Observacion> captor =
                ArgumentCaptor.forClass(Observacion.class);

        verify(observacionRepository).save(captor.capture());

        assertEquals(500, captor.getValue().getContenido().length());

        // Validar tipo de observacion
        assertEquals(TipoObservacion.GENERAL,
                captor.getValue().getTipoObservacion());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Completada", "Cancelada"})
    void noRegistraEnEstadosFinales(String nombreEstado) {
        autenticar("COORDINADOR");
        estado(nombreEstado);
        bloquearTarea();
        assertThrows(IllegalArgumentException.class, () -> servicio.registrar(ID, "Comentario", CORREO));
        verifyNoInteractions(observacionRepository);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  \t\n  "})
    void rechazaContenidoVacio(String contenido) {
        autenticar("COLABORADOR");
        bloquearTarea();
        assertThrows(IllegalArgumentException.class, () -> servicio.registrar(ID, contenido, CORREO));
        verifyNoInteractions(observacionRepository);
    }

    @Test
    void rechazaMasDe500Caracteres() {
        autenticar("COLABORADOR");
        bloquearTarea();
        assertThrows(IllegalArgumentException.class, () -> servicio.registrar(ID, "a".repeat(501), CORREO));
        verifyNoInteractions(observacionRepository);
    }

    @Test
    void rechazaColaboradorAjeno() {
        autenticar("COLABORADOR");
        Usuario otro = new Usuario();
        otro.setIdUsuario(11L);
        tarea.setResponsable(otro);
        bloquearTarea();
        assertThrows(AccessDeniedException.class, () -> servicio.registrar(ID, "Comentario", CORREO));
        verifyNoInteractions(observacionRepository);
    }

    @Test
    void rechazaColaboradorEnTareaSinAsignar() {
        autenticar("COLABORADOR");
        tarea.setResponsable(null);
        bloquearTarea();
        assertThrows(AccessDeniedException.class, () -> servicio.registrar(ID, "Comentario", CORREO));
        verifyNoInteractions(observacionRepository);
    }

    @Test
    void rechazaUsuarioInactivo() {
        autenticar("COORDINADOR");
        actor.setActivo(false);
        assertThrows(AccessDeniedException.class, () -> servicio.registrar(ID, "Comentario", CORREO));
        verifyNoInteractions(tareaRepository, observacionRepository);
    }

    @Test
    void rechazaRolNoPermitido() {
        autenticar("OTRO");
        assertThrows(AccessDeniedException.class, () -> servicio.registrar(ID, "Comentario", CORREO));
        verifyNoInteractions(tareaRepository, observacionRepository);
    }

    @Test
    void rechazaTareaInexistente() {
        autenticar("COORDINADOR");
        when(tareaRepository.findByIdTareaParaActualizar(ID)).thenReturn(Optional.empty());
        assertThrows(NoSuchElementException.class, () -> servicio.registrar(ID, "Comentario", CORREO));
        verifyNoInteractions(observacionRepository);
    }

    @Test
    void consultaNoExponeDatosDeTareaAjena() {
        when(tareaService.obtenerDetalleTarea(ID, CORREO)).thenThrow(new AccessDeniedException("Denegado"));
        assertThrows(AccessDeniedException.class, () -> servicio.consultar(ID, CORREO));
        verifyNoInteractions(observacionRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Completada", "Cancelada"})
    void consultaPermitidaEnEstadosFinalesSinRegistro(String nombreEstado) {
        estado(nombreEstado);
        when(tareaService.obtenerDetalleTarea(ID, CORREO)).thenReturn(tarea);
        when(observacionRepository.findByTarea_IdTareaOrderByFechaRegistroDescIdObservacionDesc(ID))
                .thenReturn(List.of());
        var resumen = servicio.consultar(ID, CORREO);
        assertFalse(resumen.puedeRegistrar());
        assertTrue(resumen.observaciones().isEmpty());
    }

    @Test
    void impideRegistroCuandoElEstadoEsFinal() {
        autenticar("COORDINADOR");
        estado("Pendiente");
        tarea.getEstado().setEsFinal(true);
        bloquearTarea();

        assertThrows(IllegalArgumentException.class,
                () -> servicio.registrar(
                        ID, "Comentario", CORREO));

        verifyNoInteractions(observacionRepository);
    }
}
