package com.geosinergia.gestiontareas.service;

import static org.junit.jupiter.api.Assertions.*;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.annotation.Rollback;
import org.springframework.transaction.annotation.Transactional;
import com.geosinergia.gestiontareas.repository.PrioridadRepository;
import com.geosinergia.gestiontareas.repository.UsuarioRepository;

@SpringBootTest
class HistorialConsultaIntegracionTest {
    @Autowired
    private HistorialConsultaService consulta;
    @Autowired
    private TareaService tareaService;
    @Autowired
    private UsuarioRepository usuarios;
    @Autowired
    private PrioridadRepository prioridades;

    @Test
    @Transactional
    @Rollback
    void consultaOrdenaTraduceYRespetaPermisos() {
        var coordinador = usuarios.findByRol_NombreOrderByApellidosAsc("COORDINADOR").stream()
                .filter(u -> Boolean.TRUE.equals(u.getActivo())).findFirst().orElseThrow();
        var colaboradores = usuarios.findByRol_NombreOrderByApellidosAsc("COLABORADOR").stream()
                .filter(u -> Boolean.TRUE.equals(u.getActivo())).toList();
        assertTrue(colaboradores.size() >= 2, "Se requieren dos colaboradores activos en el entorno de prueba");
        var responsable = colaboradores.get(0);
        var ajeno = colaboradores.get(1);
        var prioridad = prioridades.findAll().stream().findFirst().orElseThrow();
        var tarea = tareaService.registrarTarea("PRUEBA - CONSULTA HISTORIAL", "Tarea temporal",
                coordinador.getCorreo());
        tareaService.asignarTarea(tarea.getIdTarea(), responsable.getIdUsuario(), prioridad.getIdPrioridad(),
                LocalDate.now().plusDays(14), coordinador.getCorreo());
        tareaService.iniciarTarea(tarea.getIdTarea(), responsable.getCorreo());
        var eventos = consulta.consultar(tarea.getIdTarea(), coordinador.getCorreo());
        assertEquals(3, eventos.size());
        assertEquals("Inicio de tarea", eventos.get(0).accion());
        assertEquals("Asignación de responsable", eventos.get(1).accion());
        assertEquals("Creación de tarea", eventos.get(2).accion());
        assertTrue(eventos.get(1).cambios().stream().anyMatch(c -> c.campo().equals("Responsable")
                && c.nuevo().equals(responsable.getNombres() + " " + responsable.getApellidos())));
        assertEquals(eventos, consulta.consultar(tarea.getIdTarea(), responsable.getCorreo()));
        assertThrows(AccessDeniedException.class, () -> consulta.consultar(tarea.getIdTarea(), ajeno.getCorreo()));
    }
}
