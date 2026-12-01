package com.geosinergia.gestiontareas.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import com.geosinergia.gestiontareas.entity.*;
import com.geosinergia.gestiontareas.repository.*;

@ExtendWith(MockitoExtension.class)
class TareaServiceEstadoTest {

    @Mock
    private TareaRepository tareaRepository;

    @Mock
    private EstadoTareaRepository estadoTareaRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PrioridadRepository prioridadRepository;

    @Mock
    private HistorialTareaService historialTareaService;

    @InjectMocks
    private TareaService tareaService;

    // ==========================================
    // HU-09: INICIAR TAREA
    // ==========================================

    @Test
    void iniciarTareaPendienteRegistraCambioEstado() {

        // 1. Colaborador autenticado
        Rol rolColaborador = new Rol();
        rolColaborador.setNombre("COLABORADOR");

        Usuario colaborador = new Usuario();
        colaborador.setIdUsuario(2L);
        colaborador.setActivo(true);
        colaborador.setRol(rolColaborador);

        // 2. Creador de la tarea
        Usuario creador = new Usuario();
        creador.setIdUsuario(1L);

        // 3. Estados
        EstadoTarea pendiente = new EstadoTarea();
        pendiente.setNombre("Pendiente");

        EstadoTarea enProceso = new EstadoTarea();
        enProceso.setNombre("En proceso");

        // 4. Prioridad y fechas
        Prioridad prioridad = new Prioridad();
        prioridad.setIdPrioridad(2L);

        LocalDate fechaLimite =
                LocalDate.of(2026, 12, 10);

        LocalDateTime fechaCreacion =
                LocalDateTime.of(2026, 11, 29, 10, 0);

        // 5. Construir tarea pendiente
        Tarea tarea = new Tarea();

        tarea.setIdTarea(10L);
        tarea.setTitulo("Tarea de prueba");
        tarea.setDescripcion("Descripcion de prueba");
        tarea.setEstado(pendiente);
        tarea.setResponsable(colaborador);
        tarea.setCreador(creador);
        tarea.setPrioridad(prioridad);
        tarea.setFechaLimite(fechaLimite);
        tarea.setFechaCreacion(fechaCreacion);

        // 6. Configurar repositorios simulados
        when(usuarioRepository.findByCorreo(
                "colaborador@prueba.test"))
                .thenReturn(Optional.of(colaborador));

        when(tareaRepository.findByIdTareaParaActualizar(10L))
                .thenReturn(Optional.of(tarea));

        when(estadoTareaRepository.findByNombre(
                "En proceso"))
                .thenReturn(Optional.of(enProceso));

        when(tareaRepository.save(tarea))
                .thenReturn(tarea);

        // 7. Ejecutar operacion
        Tarea resultado = tareaService.iniciarTarea(
                10L,
                "colaborador@prueba.test");

        // 8. Verificar nuevo estado
        assertEquals(
                "En proceso",
                resultado.getEstado().getNombre());

        // 9. Verificar datos conservados
        assertEquals(
                "Tarea de prueba",
                resultado.getTitulo());

        assertEquals(
                "Descripcion de prueba",
                resultado.getDescripcion());

        assertSame(colaborador, resultado.getResponsable());
        assertSame(creador, resultado.getCreador());
        assertSame(prioridad, resultado.getPrioridad());

        assertEquals(
                fechaLimite,
                resultado.getFechaLimite());

        assertEquals(
                fechaCreacion,
                resultado.getFechaCreacion());

        // 10. Verificar guardado unico
        verify(tareaRepository, times(1))
                .save(tarea);

        // 11. Verificar historial
        verify(historialTareaService, times(1))
                .registrarEvento(
                        eq(tarea),
                        eq(colaborador),
                        eq("CAMBIO_ESTADO"),
                        eq(Map.of("estado", "Pendiente")),
                        eq(Map.of("estado", "En proceso")),
                        isNull());

        verifyNoMoreInteractions(historialTareaService);
    }

        // ==========================================
    // HU-09: PRUEBAS NEGATIVAS - INICIAR TAREA
    // ==========================================

    @Test
    void otroColaboradorNoPuedeIniciarTarea() {

        Usuario actor = crearUsuario(
                2L, "COLABORADOR", true);

        Usuario responsable = crearUsuario(
                3L, "COLABORADOR", true);

        Tarea tarea = crearTarea(
                "Pendiente", responsable);

        when(usuarioRepository.findByCorreo(
                "colaborador@prueba.test"))
                .thenReturn(Optional.of(actor));

        when(tareaRepository.findByIdTareaParaActualizar(10L))
                .thenReturn(Optional.of(tarea));

        assertThrows(
                AccessDeniedException.class,
                () -> tareaService.iniciarTarea(
                        10L, "colaborador@prueba.test"));

        assertEquals(
                "Pendiente",
                tarea.getEstado().getNombre());

        verificarSinCambios();
    }

    @Test
    void coordinadorNoPuedeIniciarTarea() {

        Usuario coordinador = crearUsuario(
                1L, "COORDINADOR", true);

        when(usuarioRepository.findByCorreo(
                "coord@prueba.test"))
                .thenReturn(Optional.of(coordinador));

        assertThrows(
                AccessDeniedException.class,
                () -> tareaService.iniciarTarea(
                        10L, "coord@prueba.test"));

        verificarSinCambios();
    }

    @Test
    void tareaSinResponsableNoPuedeIniciarse() {

        Usuario actor = crearUsuario(
                2L, "COLABORADOR", true);

        Tarea tarea = crearTarea(
                "Pendiente", null);

        when(usuarioRepository.findByCorreo(
                "colaborador@prueba.test"))
                .thenReturn(Optional.of(actor));

        when(tareaRepository.findByIdTareaParaActualizar(10L))
                .thenReturn(Optional.of(tarea));

        assertThrows(
                AccessDeniedException.class,
                () -> tareaService.iniciarTarea(
                        10L, "colaborador@prueba.test"));

        assertEquals(
                "Pendiente",
                tarea.getEstado().getNombre());

        verificarSinCambios();
    }

    @Test
    void colaboradorInactivoNoPuedeIniciarTarea() {

        Usuario actor = crearUsuario(
                2L, "COLABORADOR", false);

        when(usuarioRepository.findByCorreo(
                "colaborador@prueba.test"))
                .thenReturn(Optional.of(actor));

        assertThrows(
                AccessDeniedException.class,
                () -> tareaService.iniciarTarea(
                        10L, "colaborador@prueba.test"));

        verificarSinCambios();
    }

    @Test
    void tareaEnProcesoNoPuedeIniciarseNuevamente() {
        verificarEstadoNoPermitido("En proceso");
    }

    @Test
    void tareaEnRevisionNoPuedeIniciarse() {
        verificarEstadoNoPermitido("En revisión");
    }

    @Test
    void tareaCompletadaNoPuedeIniciarse() {
        verificarEstadoNoPermitido("Completada");
    }

    @Test
    void tareaCanceladaNoPuedeIniciarse() {
        verificarEstadoNoPermitido("Cancelada");
    }

    // ==========================================
    // METODOS AUXILIARES DE PRUEBAS
    // ==========================================

    private Usuario crearUsuario(
            Long id,
            String nombreRol,
            boolean activo) {

        Rol rol = new Rol();
        rol.setNombre(nombreRol);

        Usuario usuario = new Usuario();
        usuario.setIdUsuario(id);
        usuario.setRol(rol);
        usuario.setActivo(activo);

        return usuario;
    }

    private Tarea crearTarea(
            String nombreEstado,
            Usuario responsable) {

        EstadoTarea estado = new EstadoTarea();
        estado.setNombre(nombreEstado);

        Tarea tarea = new Tarea();
        tarea.setIdTarea(10L);
        tarea.setTitulo("Tarea de prueba");
        tarea.setDescripcion("Descripcion de prueba");
        tarea.setEstado(estado);
        tarea.setResponsable(responsable);

        return tarea;
    }

    private void verificarSinCambios() {

        verify(tareaRepository, never())
                .save(any(Tarea.class));

        verifyNoInteractions(
                estadoTareaRepository,
                historialTareaService);
    }

    private void verificarEstadoNoPermitido(
            String nombreEstado) {

        Usuario actor = crearUsuario(
                2L, "COLABORADOR", true);

        Tarea tarea = crearTarea(
                nombreEstado, actor);

        when(usuarioRepository.findByCorreo(
                "colaborador@prueba.test"))
                .thenReturn(Optional.of(actor));

        when(tareaRepository.findByIdTareaParaActualizar(10L))
                .thenReturn(Optional.of(tarea));

        assertThrows(
                IllegalArgumentException.class,
                () -> tareaService.iniciarTarea(
                        10L, "colaborador@prueba.test"));

        assertEquals(
                nombreEstado,
                tarea.getEstado().getNombre());

        verificarSinCambios();
    }
}