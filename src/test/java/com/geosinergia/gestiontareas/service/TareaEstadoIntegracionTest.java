package com.geosinergia.gestiontareas.service;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.Rollback;
import org.springframework.transaction.annotation.Transactional;

import com.geosinergia.gestiontareas.entity.HistorialTarea;
import com.geosinergia.gestiontareas.entity.Prioridad;
import com.geosinergia.gestiontareas.entity.Tarea;
import com.geosinergia.gestiontareas.entity.Usuario;

import com.geosinergia.gestiontareas.repository.HistorialTareaRepository;
import com.geosinergia.gestiontareas.repository.PrioridadRepository;
import com.geosinergia.gestiontareas.repository.TareaRepository;
import com.geosinergia.gestiontareas.repository.UsuarioRepository;

import jakarta.persistence.EntityManager;

@SpringBootTest
class TareaEstadoIntegracionTest {

    @Autowired
    private TareaService tareaService;

    @Autowired
    private TareaRepository tareaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PrioridadRepository prioridadRepository;

    @Autowired
    private HistorialTareaRepository historialRepository;

    @Autowired
    private EntityManager entityManager;

    // ==========================================
    // HU-09: INICIAR TAREA - INTEGRACION MYSQL
    // ==========================================

    @Test
    @Transactional
    @Rollback
    void iniciarTareaGuardaEstadoEHistorialEnMySQL() {

        // 1. Obtener coordinador activo
        Usuario coordinador = usuarioRepository
                .findByRol_NombreOrderByApellidosAsc(
                        "COORDINADOR")
                .stream()
                .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No existe coordinador activo para la prueba."));

        // 2. Obtener colaborador activo
        Usuario colaborador = usuarioRepository
                .findByRol_NombreOrderByApellidosAsc(
                        "COLABORADOR")
                .stream()
                .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No existe colaborador activo para la prueba."));

        // 3. Obtener prioridad existente
        Prioridad prioridad = prioridadRepository
                .findAll()
                .stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No existe prioridad para la prueba."));

        // 4. Crear tarea temporal
        Tarea tarea = tareaService.registrarTarea(
                "PRUEBA HU-09 - INICIAR TAREA",
                "Validar cambio de estado e historial en MySQL.",
                coordinador.getCorreo());

        Long idTarea = tarea.getIdTarea();

        LocalDate fechaLimite =
                LocalDate.now().plusDays(14);

        // 5. Asignar tarea
        tareaService.asignarTarea(
                idTarea,
                colaborador.getIdUsuario(),
                prioridad.getIdPrioridad(),
                fechaLimite,
                coordinador.getCorreo());

        entityManager.flush();
        entityManager.clear();

        // 6. Consultar datos originales
        Tarea tareaOriginal = tareaRepository
                .findByIdTarea(idTarea)
                .orElseThrow();

        assertEquals(
                "Pendiente",
                tareaOriginal.getEstado().getNombre());

        String tituloAnterior =
                tareaOriginal.getTitulo();

        String descripcionAnterior =
                tareaOriginal.getDescripcion();

        Long idCreadorAnterior =
                tareaOriginal.getCreador().getIdUsuario();

        Long idResponsableAnterior =
                tareaOriginal.getResponsable().getIdUsuario();

        Long idPrioridadAnterior =
                tareaOriginal.getPrioridad().getIdPrioridad();

        LocalDateTime fechaCreacionAnterior =
                tareaOriginal.getFechaCreacion();

        // 7. Consultar historial anterior
        List<HistorialTarea> historialAnterior =
                historialRepository
                        .findByTarea_IdTareaOrderByFechaEventoDescIdHistorialDesc(
                                idTarea);

        int cantidadAnterior =
                historialAnterior.size();

        assertFalse(historialAnterior.isEmpty());

        assertEquals(
                "ASIGNACION",
                historialAnterior.get(0).getTipoEvento());

        Long idEventoAsignacion =
                historialAnterior.get(0).getIdHistorial();

        // 8. Iniciar tarea
        tareaService.iniciarTarea(
                idTarea,
                colaborador.getCorreo());

        // 9. Forzar escritura y limpiar contexto JPA
        entityManager.flush();
        entityManager.clear();

        // 10. Consultar tarea actualizada
        Tarea tareaActualizada = tareaRepository
                .findByIdTarea(idTarea)
                .orElseThrow();

        assertEquals(
                "En proceso",
                tareaActualizada.getEstado().getNombre());

        // 11. Verificar datos conservados
        assertEquals(
                tituloAnterior,
                tareaActualizada.getTitulo());

        assertEquals(
                descripcionAnterior,
                tareaActualizada.getDescripcion());

        assertEquals(
                idCreadorAnterior,
                tareaActualizada.getCreador().getIdUsuario());

        assertEquals(
                idResponsableAnterior,
                tareaActualizada.getResponsable().getIdUsuario());

        assertEquals(
                idPrioridadAnterior,
                tareaActualizada.getPrioridad().getIdPrioridad());

        assertEquals(
                fechaLimite,
                tareaActualizada.getFechaLimite());

        assertEquals(
                fechaCreacionAnterior,
                tareaActualizada.getFechaCreacion());

        // 12. Consultar historial actualizado
        List<HistorialTarea> historialNuevo =
                historialRepository
                        .findByTarea_IdTareaOrderByFechaEventoDescIdHistorialDesc(
                                idTarea);

        // Exactamente un evento adicional
        assertEquals(
                cantidadAnterior + 1,
                historialNuevo.size());

        HistorialTarea evento = historialNuevo.get(0);

        assertEquals(
                "CAMBIO_ESTADO",
                evento.getTipoEvento());

        assertEquals(
                colaborador.getIdUsuario(),
                evento.getUsuarioActor().getIdUsuario());

        assertEquals(
                idTarea,
                evento.getTarea().getIdTarea());

        assertEquals(
                Map.of("estado", "Pendiente"),
                evento.getValorAnterior());

        assertEquals(
                Map.of("estado", "En proceso"),
                evento.getValorNuevo());

        assertNull(evento.getMotivo());
        assertNotNull(evento.getFechaEvento());

        // 13. Verificar que el historial anterior se conserva
        assertTrue(
                historialNuevo.stream()
                        .anyMatch(h ->
                                idEventoAsignacion.equals(
                                        h.getIdHistorial())
                                && "ASIGNACION".equals(
                                        h.getTipoEvento())));
    }
}