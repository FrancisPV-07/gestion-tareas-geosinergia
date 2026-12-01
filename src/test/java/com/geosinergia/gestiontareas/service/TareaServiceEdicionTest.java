package com.geosinergia.gestiontareas.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.LinkedHashMap;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import com.geosinergia.gestiontareas.dto.EdicionTareaForm;
import com.geosinergia.gestiontareas.entity.*;
import com.geosinergia.gestiontareas.repository.*;

@ExtendWith(MockitoExtension.class)
class TareaServiceEdicionTest {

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

    @Test
    void editarTituloYDescripcionConservaDatosYRegistraEvento() {

        // 1. Coordinador autenticado
        Rol rolCoordinador = new Rol();
        rolCoordinador.setNombre("COORDINADOR");

        Usuario coordinador = new Usuario();
        coordinador.setIdUsuario(1L);
        coordinador.setActivo(true);
        coordinador.setRol(rolCoordinador);

        // 2. Creador y responsable de la tarea
        Usuario creador = new Usuario();
        creador.setIdUsuario(1L);

        Usuario responsable = new Usuario();
        responsable.setIdUsuario(3L);

        // 3. Prioridad y estado
        Prioridad prioridad = new Prioridad();
        prioridad.setIdPrioridad(2L);

        EstadoTarea enProceso = new EstadoTarea();
        enProceso.setNombre("En proceso");

        LocalDate fechaLimite =
                LocalDate.of(2026, 12, 10);

        LocalDateTime fechaCreacion =
                LocalDateTime.of(2026, 11, 20, 10, 0);

        // 4. Construir tarea original
        Tarea tarea = new Tarea();
        tarea.setIdTarea(10L);
        tarea.setTitulo("Titulo original");
        tarea.setDescripcion("Descripcion original");
        tarea.setEstado(enProceso);
        tarea.setCreador(creador);
        tarea.setFechaCreacion(fechaCreacion);
        tarea.setResponsable(responsable);
        tarea.setPrioridad(prioridad);
        tarea.setFechaLimite(fechaLimite);

        // 5. Formulario con los cambios
        EdicionTareaForm formulario =
                new EdicionTareaForm();

        formulario.setTitulo("  Titulo actualizado  ");
        formulario.setDescripcion(
                "  Descripcion actualizada  ");
        formulario.setIdPrioridad(2L);
        formulario.setFechaLimite(fechaLimite);
        formulario.setAccionResponsable("MANTENER");

        // 6. Configurar repositorios simulados
        when(usuarioRepository.findByCorreo(
                "coord@prueba.test"))
                .thenReturn(Optional.of(coordinador));

        when(tareaRepository.findByIdTareaParaActualizar(10L))
                .thenReturn(Optional.of(tarea));

        when(prioridadRepository.findById(2L))
                .thenReturn(Optional.of(prioridad));

        when(tareaRepository.save(tarea))
                .thenReturn(tarea);

        // 7. Ejecutar la edicion
        Tarea resultado = tareaService.editarTarea(
                10L,
                formulario,
                "coord@prueba.test");

        // 8. Verificar los cambios
        assertEquals(
                "Titulo actualizado",
                resultado.getTitulo());

        assertEquals(
                "Descripcion actualizada",
                resultado.getDescripcion());

        // 9. Verificar datos conservados
        assertSame(responsable, resultado.getResponsable());
        assertSame(prioridad, resultado.getPrioridad());
        assertEquals(fechaLimite, resultado.getFechaLimite());

        assertSame(creador, resultado.getCreador());
        assertEquals(fechaCreacion, resultado.getFechaCreacion());

        assertEquals(
                "En proceso",
                resultado.getEstado().getNombre());

        // 10. Verificar guardado unico
        verify(tareaRepository, times(1))
                .save(tarea);

        // 11. Verificar evento EDICION
        verify(historialTareaService, times(1))
                .registrarEvento(
                        eq(tarea),
                        eq(coordinador),
                        eq("EDICION"),
                        eq(Map.of(
                                "titulo", "Titulo original",
                                "descripcion", "Descripcion original")),
                        eq(Map.of(
                                "titulo", "Titulo actualizado",
                                "descripcion", "Descripcion actualizada")),
                        isNull());

        // No debe duplicar eventos
        verifyNoMoreInteractions(historialTareaService);
    }

    // ==========================================
    // HU-06: VALIDAR PERMISOS DE EDICION
    // ==========================================

    @Test
    void colaboradorNoPuedeEditarTarea() {

        // Preparar colaborador autenticado
        Rol rolColaborador = new Rol();
        rolColaborador.setNombre("COLABORADOR");

        Usuario colaborador = new Usuario();
        colaborador.setIdUsuario(2L);
        colaborador.setActivo(true);
        colaborador.setRol(rolColaborador);

        EdicionTareaForm formulario =
                new EdicionTareaForm();

        formulario.setTitulo("Titulo modificado");
        formulario.setDescripcion("Descripcion modificada");
        formulario.setAccionResponsable("MANTENER");

        when(usuarioRepository.findByCorreo(
                "colaborador@prueba.test"))
                .thenReturn(Optional.of(colaborador));

        // Un colaborador no debe editar
        assertThrows(
                AccessDeniedException.class,
                () -> tareaService.editarTarea(
                        10L,
                        formulario,
                        "colaborador@prueba.test")
        );

        // No debe consultar ni modificar tareas
        verifyNoInteractions(
                tareaRepository,
                historialTareaService);
    }

    // ==========================================
    // HU-06: VALIDAR ESTADOS NO PERMITIDOS
    // ==========================================

    @Test
    void noPermiteEditarTareasEnEstadosNoPermitidos() {

        // Preparar coordinador
        Rol rolCoordinador = new Rol();
        rolCoordinador.setNombre("COORDINADOR");

        Usuario coordinador = new Usuario();
        coordinador.setIdUsuario(1L);
        coordinador.setActivo(true);
        coordinador.setRol(rolCoordinador);

        // Preparar tarea
        Tarea tarea = new Tarea();
        tarea.setIdTarea(10L);
        tarea.setTitulo("Titulo original");
        tarea.setDescripcion("Descripcion original");

        // Preparar formulario
        EdicionTareaForm formulario =
                new EdicionTareaForm();

        formulario.setTitulo("Titulo actualizado");
        formulario.setDescripcion("Descripcion actualizada");
        formulario.setAccionResponsable("MANTENER");

        when(usuarioRepository.findByCorreo(
                "coord@prueba.test"))
                .thenReturn(Optional.of(coordinador));

        when(tareaRepository.findByIdTareaParaActualizar(10L))
                .thenReturn(Optional.of(tarea));

        String[] estadosNoPermitidos = {
                "En revisión",
                "Completada",
                "Cancelada"
        };

        // Comprobar cada estado
        for (String nombreEstado : estadosNoPermitidos) {

            EstadoTarea estado = new EstadoTarea();
            estado.setNombre(nombreEstado);

            tarea.setEstado(estado);

            assertThrows(
                    IllegalArgumentException.class,
                    () -> tareaService.editarTarea(
                            10L,
                            formulario,
                            "coord@prueba.test")
            );

            // Deben conservarse los datos
            assertEquals(
                    "Titulo original",
                    tarea.getTitulo());

            assertEquals(
                    "Descripcion original",
                    tarea.getDescripcion());
        }

        // Ninguna operacion debe guardarse
        verify(tareaRepository, never())
                .save(any(Tarea.class));

        verifyNoInteractions(historialTareaService);
    }

    // ==========================================
    // HU-06: EVITAR EDICIONES SIN CAMBIOS
    // ==========================================

    @Test
    void noPermiteGuardarEdicionSinCambios() {

        // Preparar coordinador
        Rol rolCoordinador = new Rol();
        rolCoordinador.setNombre("COORDINADOR");

        Usuario coordinador = new Usuario();
        coordinador.setIdUsuario(1L);
        coordinador.setActivo(true);
        coordinador.setRol(rolCoordinador);

        // Preparar estado
        EstadoTarea pendiente = new EstadoTarea();
        pendiente.setNombre("Pendiente");

        // Tarea sin asignar
        Tarea tarea = new Tarea();
        tarea.setIdTarea(10L);
        tarea.setTitulo("Titulo original");
        tarea.setDescripcion("Descripcion original");
        tarea.setEstado(pendiente);
        tarea.setResponsable(null);
        tarea.setPrioridad(null);
        tarea.setFechaLimite(null);

        // Formulario con valores identicos
        EdicionTareaForm formulario =
                new EdicionTareaForm();

        formulario.setTitulo("Titulo original");
        formulario.setDescripcion("Descripcion original");
        formulario.setAccionResponsable("MANTENER");

        when(usuarioRepository.findByCorreo(
                "coord@prueba.test"))
                .thenReturn(Optional.of(coordinador));

        when(tareaRepository.findByIdTareaParaActualizar(10L))
                .thenReturn(Optional.of(tarea));

        // No debe aceptar una edicion vacia
        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> tareaService.editarTarea(
                        10L,
                        formulario,
                        "coord@prueba.test")
        );

        assertEquals(
                "No se detectaron cambios para guardar.",
                error.getMessage());

        // No modificar MySQL ni generar historial
        verify(tareaRepository, never())
                .save(any(Tarea.class));

        verifyNoInteractions(historialTareaService);
    }

    // ==========================================
    // HU-06: EDITAR PRIORIDAD Y FECHA LIMITE
    // ==========================================

    @Test
    void editarPrioridadYFechaRegistraSoloCamposModificados() {

        Rol rol = new Rol();
        rol.setNombre("COORDINADOR");

        Usuario coordinador = new Usuario();
        coordinador.setIdUsuario(1L);
        coordinador.setActivo(true);
        coordinador.setRol(rol);

        Usuario responsable = new Usuario();
        responsable.setIdUsuario(3L);

        Prioridad prioridadAnterior = new Prioridad();
        prioridadAnterior.setIdPrioridad(2L);

        Prioridad prioridadNueva = new Prioridad();
        prioridadNueva.setIdPrioridad(3L);

        EstadoTarea pendiente = new EstadoTarea();
        pendiente.setNombre("Pendiente");

        LocalDate fechaAnterior = LocalDate.now().plusDays(7);
        LocalDate fechaNueva = LocalDate.now().plusDays(21);

        Tarea tarea = new Tarea();
        tarea.setIdTarea(10L);
        tarea.setTitulo("Revisar sensores");
        tarea.setDescripcion("Verificar funcionamiento");
        tarea.setEstado(pendiente);
        tarea.setResponsable(responsable);
        tarea.setPrioridad(prioridadAnterior);
        tarea.setFechaLimite(fechaAnterior);

        EdicionTareaForm formulario = new EdicionTareaForm();
        formulario.setTitulo("Revisar sensores");
        formulario.setDescripcion("Verificar funcionamiento");
        formulario.setIdPrioridad(3L);
        formulario.setFechaLimite(fechaNueva);
        formulario.setAccionResponsable("MANTENER");

        when(usuarioRepository.findByCorreo("coord@prueba.test"))
                .thenReturn(Optional.of(coordinador));

        when(tareaRepository.findByIdTareaParaActualizar(10L))
                .thenReturn(Optional.of(tarea));

        when(prioridadRepository.findById(3L))
                .thenReturn(Optional.of(prioridadNueva));

        when(tareaRepository.save(tarea))
                .thenReturn(tarea);

        // Ejecutar
        Tarea resultado = tareaService.editarTarea(
                10L, formulario, "coord@prueba.test");

        // Verificar cambios
        assertSame(prioridadNueva, resultado.getPrioridad());
        assertEquals(fechaNueva, resultado.getFechaLimite());
        assertSame(responsable, resultado.getResponsable());

        assertEquals("Revisar sensores", resultado.getTitulo());
        assertEquals(
                "Verificar funcionamiento",
                resultado.getDescripcion());

        verify(tareaRepository, times(1)).save(tarea);

        // El historial contiene solamente los campos modificados
        verify(historialTareaService, times(1)).registrarEvento(
                eq(tarea),
                eq(coordinador),
                eq("EDICION"),
                eq(Map.of(
                        "prioridadId", 2L,
                        "fechaLimite", fechaAnterior.toString())),
                eq(Map.of(
                        "prioridadId", 3L,
                        "fechaLimite", fechaNueva.toString())),
                isNull());

        verifyNoMoreInteractions(historialTareaService);
    }

    // ==========================================
    // HU-06: EDITAR TITULO Y REASIGNAR
    // ==========================================

    @Test
    void editarTituloYReasignarRegistraDosEventosDiferentes() {

        Rol rolCoordinador = new Rol();
        rolCoordinador.setNombre("COORDINADOR");

        Usuario coordinador = new Usuario();
        coordinador.setIdUsuario(1L);
        coordinador.setActivo(true);
        coordinador.setRol(rolCoordinador);

        Rol rolColaborador = new Rol();
        rolColaborador.setNombre("COLABORADOR");

        Usuario anteriorResponsable = new Usuario();
        anteriorResponsable.setIdUsuario(3L);
        anteriorResponsable.setRol(rolColaborador);

        Usuario nuevoResponsable = new Usuario();
        nuevoResponsable.setIdUsuario(4L);
        nuevoResponsable.setActivo(true);
        nuevoResponsable.setRol(rolColaborador);

        Prioridad prioridad = new Prioridad();
        prioridad.setIdPrioridad(2L);

        EstadoTarea enProceso = new EstadoTarea();
        enProceso.setNombre("En proceso");

        EstadoTarea pendiente = new EstadoTarea();
        pendiente.setNombre("Pendiente");

        LocalDate fechaLimite = LocalDate.now().plusDays(14);

        Tarea tarea = new Tarea();
        tarea.setIdTarea(10L);
        tarea.setTitulo("Titulo original");
        tarea.setDescripcion("Descripcion conservada");
        tarea.setEstado(enProceso);
        tarea.setResponsable(anteriorResponsable);
        tarea.setPrioridad(prioridad);
        tarea.setFechaLimite(fechaLimite);

        EdicionTareaForm formulario = new EdicionTareaForm();
        formulario.setTitulo("Titulo actualizado");
        formulario.setDescripcion("Descripcion conservada");
        formulario.setIdPrioridad(2L);
        formulario.setFechaLimite(fechaLimite);
        formulario.setAccionResponsable("REASIGNAR");
        formulario.setIdNuevoResponsable(4L);
        formulario.setMotivoResponsable("Cambio de equipo");

        when(usuarioRepository.findByCorreo("coord@prueba.test"))
                .thenReturn(Optional.of(coordinador));

        when(tareaRepository.findByIdTareaParaActualizar(10L))
                .thenReturn(Optional.of(tarea));

        when(usuarioRepository.findById(4L))
                .thenReturn(Optional.of(nuevoResponsable));

        when(prioridadRepository.findById(2L))
                .thenReturn(Optional.of(prioridad));

        when(estadoTareaRepository.findByNombre("Pendiente"))
                .thenReturn(Optional.of(pendiente));

        when(tareaRepository.save(tarea))
                .thenReturn(tarea);

        // Ejecutar edición y reasignación combinadas
        Tarea resultado = tareaService.editarTarea(
                10L, formulario, "coord@prueba.test");

        assertEquals("Titulo actualizado", resultado.getTitulo());
        assertSame(nuevoResponsable, resultado.getResponsable());
        assertSame(prioridad, resultado.getPrioridad());
        assertEquals(fechaLimite, resultado.getFechaLimite());
        assertEquals("Pendiente", resultado.getEstado().getNombre());

        verify(tareaRepository, times(1)).save(tarea);

        // Verificar orden y contenido de los dos eventos
        org.mockito.InOrder orden = inOrder(historialTareaService);

        orden.verify(historialTareaService).registrarEvento(
                eq(tarea),
                eq(coordinador),
                eq("REASIGNACION"),
                eq(Map.of(
                        "responsableId", 3L,
                        "prioridadId", 2L,
                        "fechaLimite", fechaLimite.toString(),
                        "estado", "En proceso")),
                eq(Map.of(
                        "responsableId", 4L,
                        "prioridadId", 2L,
                        "fechaLimite", fechaLimite.toString(),
                        "estado", "Pendiente")),
                eq("Cambio de equipo"));

        orden.verify(historialTareaService).registrarEvento(
                eq(tarea),
                eq(coordinador),
                eq("EDICION"),
                eq(Map.of("titulo", "Titulo original")),
                eq(Map.of("titulo", "Titulo actualizado")),
                isNull());

        // No debe haber eventos adicionales
        orden.verifyNoMoreInteractions();
    }

    // ==========================================
    // HU-06: EDITAR TITULO Y DESASIGNAR
    // ==========================================

    @Test
    void editarTituloYDesasignarRegistraDosEventosDiferentes() {

        // 1. Coordinador autenticado
        Rol rolCoordinador = new Rol();
        rolCoordinador.setNombre("COORDINADOR");

        Usuario coordinador = new Usuario();
        coordinador.setIdUsuario(1L);
        coordinador.setActivo(true);
        coordinador.setRol(rolCoordinador);

        // 2. Responsable actual
        Usuario responsable = new Usuario();
        responsable.setIdUsuario(3L);

        // 3. Prioridad y estados
        Prioridad prioridad = new Prioridad();
        prioridad.setIdPrioridad(2L);

        EstadoTarea enProceso = new EstadoTarea();
        enProceso.setNombre("En proceso");

        EstadoTarea pendiente = new EstadoTarea();
        pendiente.setNombre("Pendiente");

        LocalDate fechaLimite = LocalDate.now().plusDays(14);

        // 4. Construir tarea original
        Tarea tarea = new Tarea();
        tarea.setIdTarea(10L);
        tarea.setTitulo("Revision inicial");
        tarea.setDescripcion("Verificar funcionamiento");
        tarea.setEstado(enProceso);
        tarea.setResponsable(responsable);
        tarea.setPrioridad(prioridad);
        tarea.setFechaLimite(fechaLimite);

        // 5. Formulario de edicion y desasignacion
        EdicionTareaForm formulario = new EdicionTareaForm();
        formulario.setTitulo("Revision actualizada");
        formulario.setDescripcion("Verificar funcionamiento");
        formulario.setAccionResponsable("DESASIGNAR");
        formulario.setMotivoResponsable("Cambio de organizacion");

        // 6. Configurar repositorios
        when(usuarioRepository.findByCorreo("coord@prueba.test"))
                .thenReturn(Optional.of(coordinador));

        when(tareaRepository.findByIdTareaParaActualizar(10L))
                .thenReturn(Optional.of(tarea));

        when(estadoTareaRepository.findByNombre("Pendiente"))
                .thenReturn(Optional.of(pendiente));

        when(tareaRepository.save(tarea))
                .thenReturn(tarea);

        // 7. Ejecutar edicion
        Tarea resultado = tareaService.editarTarea(
                10L,
                formulario,
                "coord@prueba.test");

        // 8. Verificar resultado
        assertEquals("Revision actualizada", resultado.getTitulo());
        assertEquals(
                "Verificar funcionamiento",
                resultado.getDescripcion());

        assertNull(resultado.getResponsable());
        assertNull(resultado.getPrioridad());
        assertNull(resultado.getFechaLimite());

        assertEquals(
                "Pendiente",
                resultado.getEstado().getNombre());

        verify(tareaRepository, times(1)).save(tarea);

        // 9. Valores anteriores de la desasignacion
        Map<String, Object> anteriorResponsable =
                new LinkedHashMap<>();

        anteriorResponsable.put("responsableId", 3L);
        anteriorResponsable.put("prioridadId", 2L);
        anteriorResponsable.put(
                "fechaLimite", fechaLimite.toString());
        anteriorResponsable.put("estado", "En proceso");

        // 10. Valores nuevos de la desasignacion
        Map<String, Object> nuevoResponsable =
                new LinkedHashMap<>();

        nuevoResponsable.put("responsableId", null);
        nuevoResponsable.put("prioridadId", null);
        nuevoResponsable.put("fechaLimite", null);
        nuevoResponsable.put("estado", "Pendiente");

        // 11. Comprobar los dos eventos, sin duplicados
        org.mockito.InOrder orden = inOrder(historialTareaService);

        orden.verify(historialTareaService).registrarEvento(
                eq(tarea),
                eq(coordinador),
                eq("DESASIGNACION"),
                eq(anteriorResponsable),
                eq(nuevoResponsable),
                eq("Cambio de organizacion"));

        orden.verify(historialTareaService).registrarEvento(
                eq(tarea),
                eq(coordinador),
                eq("EDICION"),
                eq(Map.of("titulo", "Revision inicial")),
                eq(Map.of("titulo", "Revision actualizada")),
                isNull());

        orden.verifyNoMoreInteractions();
    }

    // ==========================================
    // HU-06: DESASIGNACION SIN MOTIVO
    // ==========================================

    @Test
    void noPermiteDesasignarDesdeEdicionSinMotivo() {

        // 1. Coordinador
        Rol rol = new Rol();
        rol.setNombre("COORDINADOR");

        Usuario coordinador = new Usuario();
        coordinador.setIdUsuario(1L);
        coordinador.setActivo(true);
        coordinador.setRol(rol);

        // 2. Tarea asignada
        Usuario responsable = new Usuario();
        responsable.setIdUsuario(3L);

        EstadoTarea pendiente = new EstadoTarea();
        pendiente.setNombre("Pendiente");

        Tarea tarea = new Tarea();
        tarea.setIdTarea(10L);
        tarea.setTitulo("Tarea original");
        tarea.setDescripcion("Descripcion original");
        tarea.setEstado(pendiente);
        tarea.setResponsable(responsable);

        // 3. Formulario sin motivo
        EdicionTareaForm formulario = new EdicionTareaForm();
        formulario.setTitulo("Titulo actualizado");
        formulario.setDescripcion("Descripcion original");
        formulario.setAccionResponsable("DESASIGNAR");
        formulario.setMotivoResponsable("   ");

        when(usuarioRepository.findByCorreo("coord@prueba.test"))
                .thenReturn(Optional.of(coordinador));

        when(tareaRepository.findByIdTareaParaActualizar(10L))
                .thenReturn(Optional.of(tarea));

        // 4. La operacion debe rechazarse
        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> tareaService.editarTarea(
                        10L,
                        formulario,
                        "coord@prueba.test"));

        assertEquals(
                "Debe indicar el motivo de la operacion.",
                error.getMessage());

        // 5. No deben producirse modificaciones
        assertSame(responsable, tarea.getResponsable());
        assertEquals("Tarea original", tarea.getTitulo());

        verify(tareaRepository, never())
                .save(org.mockito.ArgumentMatchers.any(Tarea.class));

        verifyNoInteractions(historialTareaService);
    }

}
