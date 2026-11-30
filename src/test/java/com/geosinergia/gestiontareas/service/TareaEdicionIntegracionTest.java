package com.geosinergia.gestiontareas.service;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.Rollback;
import org.springframework.transaction.annotation.Transactional;

import com.geosinergia.gestiontareas.dto.EdicionTareaForm;
import com.geosinergia.gestiontareas.entity.HistorialTarea;
import com.geosinergia.gestiontareas.entity.Tarea;
import com.geosinergia.gestiontareas.entity.Usuario;
import com.geosinergia.gestiontareas.repository.HistorialTareaRepository;
import com.geosinergia.gestiontareas.repository.TareaRepository;
import com.geosinergia.gestiontareas.repository.UsuarioRepository;

import jakarta.persistence.EntityManager;

@SpringBootTest
class TareaEdicionIntegracionTest {

    @Autowired
    private TareaService tareaService;

    @Autowired
    private TareaRepository tareaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private HistorialTareaRepository historialRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    @Transactional
    @Rollback
    void editarTareaGuardaCambiosEHistorialEnMySQL() {

        // 1. Obtener coordinador activo
        Usuario coordinador = usuarioRepository
                .findByRol_NombreOrderByApellidosAsc("COORDINADOR")
                .stream()
                .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No existe coordinador activo para la prueba."));

        // 2. Crear tarea temporal sin asignar
        Tarea tarea = tareaService.registrarTarea(
                "PRUEBA HU-06 - EDICION MYSQL",
                "Descripcion temporal antes de editar.",
                coordinador.getCorreo());

        Long idTarea = tarea.getIdTarea();

        entityManager.flush();
        entityManager.clear();

        // 3. Consultar valores originales
        Tarea tareaOriginal = tareaRepository
                .findByIdTarea(idTarea)
                .orElseThrow();

        String tituloAnterior = tareaOriginal.getTitulo();
        String descripcionAnterior =
                tareaOriginal.getDescripcion();

        Long idCreadorAnterior =
                tareaOriginal.getCreador().getIdUsuario();

        LocalDateTime fechaCreacionAnterior =
                tareaOriginal.getFechaCreacion();

        // 4. Contar eventos existentes
        int cantidadAnterior = historialRepository
                .findByTarea_IdTareaOrderByFechaEventoDescIdHistorialDesc(
                        idTarea)
                .size();

        // 5. Preparar formulario de edicion
        EdicionTareaForm formulario =
                new EdicionTareaForm();

        formulario.setTitulo(
                "PRUEBA HU-06 - EDITADA");

        formulario.setDescripcion(
                "Descripcion temporal modificada desde prueba.");

        formulario.setAccionResponsable("MANTENER");

        // La tarea no tiene responsable
        formulario.setIdPrioridad(null);
        formulario.setFechaLimite(null);

        // 6. Ejecutar edicion
        tareaService.editarTarea(
                idTarea,
                formulario,
                coordinador.getCorreo());

        // 7. Forzar escritura SQL y limpiar JPA
        entityManager.flush();
        entityManager.clear();

        // 8. Consultar tarea nuevamente desde MySQL
        Tarea tareaActualizada = tareaRepository
                .findByIdTarea(idTarea)
                .orElseThrow();

        assertEquals(
                "PRUEBA HU-06 - EDITADA",
                tareaActualizada.getTitulo());

        assertEquals(
                "Descripcion temporal modificada desde prueba.",
                tareaActualizada.getDescripcion());

        // 9. Comprobar datos conservados
        assertNull(tareaActualizada.getResponsable());
        assertNull(tareaActualizada.getPrioridad());
        assertNull(tareaActualizada.getFechaLimite());

        assertEquals(
                "Pendiente",
                tareaActualizada.getEstado().getNombre());

        assertEquals(
                idCreadorAnterior,
                tareaActualizada.getCreador().getIdUsuario());

        assertEquals(
                fechaCreacionAnterior,
                tareaActualizada.getFechaCreacion());

        // 10. Consultar historial guardado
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
                "EDICION",
                evento.getTipoEvento());

        assertEquals(
                coordinador.getIdUsuario(),
                evento.getUsuarioActor().getIdUsuario());

        assertNull(evento.getMotivo());

        // 11. Verificar valores originales del JSON
        assertEquals(
                Map.of(
                        "titulo", tituloAnterior,
                        "descripcion", descripcionAnterior),
                evento.getValorAnterior());

        // 12. Verificar valores actualizados del JSON
        assertEquals(
                Map.of(
                        "titulo", "PRUEBA HU-06 - EDITADA",
                        "descripcion",
                        "Descripcion temporal modificada desde prueba."),
                evento.getValorNuevo());
    }
}
