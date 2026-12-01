package com.geosinergia.gestiontareas.service;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.Rollback;
import org.springframework.transaction.annotation.Transactional;

import com.geosinergia.gestiontareas.entity.HistorialTarea;
import com.geosinergia.gestiontareas.entity.Tarea;
import com.geosinergia.gestiontareas.entity.Usuario;
import com.geosinergia.gestiontareas.repository.HistorialTareaRepository;
import com.geosinergia.gestiontareas.repository.TareaRepository;
import com.geosinergia.gestiontareas.repository.UsuarioRepository;

import jakarta.persistence.EntityManager;

@SpringBootTest
class TareaCreacionHistorialIntegracionTest {

    @Autowired private TareaService tareaService;
    @Autowired private TareaRepository tareaRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private HistorialTareaRepository historialRepository;
    @Autowired private EntityManager entityManager;

    @Test
    @Transactional
    @Rollback
    void registrarTareaGeneraUnEventoCreacionEnMySQL() {
        Usuario coordinador = usuarioRepository
                .findByRol_NombreOrderByApellidosAsc("COORDINADOR")
                .stream()
                .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                .findFirst()
                .orElseThrow();

        Long idActor = coordinador.getIdUsuario();
        String titulo = "PRUEBA HU-04 - CREACION";
        String descripcion = "Validar auditoria de creacion con rollback.";

        Tarea tarea = tareaService.registrarTarea(
                " " + titulo + " ",
                " " + descripcion + " ",
                coordinador.getCorreo());
        Long idTarea = tarea.getIdTarea();
        assertNotNull(idTarea);

        entityManager.flush();
        entityManager.clear();

        Tarea persistida = tareaRepository.findByIdTarea(idTarea)
                .orElseThrow();
        assertEquals(titulo, persistida.getTitulo());
        assertEquals(descripcion, persistida.getDescripcion());
        assertEquals(idActor, persistida.getCreador().getIdUsuario());
        assertEquals("Pendiente", persistida.getEstado().getNombre());
        assertNull(persistida.getResponsable());
        assertNull(persistida.getPrioridad());
        assertNull(persistida.getFechaLimite());

        var eventos = historialRepository
                .findByTarea_IdTareaOrderByFechaEventoDescIdHistorialDesc(idTarea);
        assertEquals(1, eventos.size());
        HistorialTarea evento = eventos.get(0);
        assertEquals("CREACION", evento.getTipoEvento());
        assertEquals(idTarea, evento.getTarea().getIdTarea());
        assertEquals(idActor, evento.getUsuarioActor().getIdUsuario());
        assertNotNull(evento.getFechaEvento());
        assertNull(evento.getValorAnterior());
        assertNull(evento.getMotivo());
        assertEquals(Map.of(
                "titulo", titulo,
                "descripcion", descripcion,
                "estado", "Pendiente"), evento.getValorNuevo());
    }
}
