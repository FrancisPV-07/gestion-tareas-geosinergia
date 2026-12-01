package com.geosinergia.gestiontareas.service;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.List;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.annotation.Rollback;
import org.springframework.transaction.annotation.Transactional;

import com.geosinergia.gestiontareas.entity.Usuario;
import com.geosinergia.gestiontareas.entity.TipoObservacion;
import com.geosinergia.gestiontareas.repository.HistorialTareaRepository;
import com.geosinergia.gestiontareas.repository.ObservacionRepository;
import com.geosinergia.gestiontareas.repository.PrioridadRepository;
import com.geosinergia.gestiontareas.repository.TareaRepository;
import com.geosinergia.gestiontareas.repository.UsuarioRepository;

@SpringBootTest
class ObservacionIntegracionTest {

    @Autowired private TareaService tareaService;
    @Autowired private ObservacionService observacionService;
    @Autowired private TareaRepository tareaRepository;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private PrioridadRepository prioridadRepository;
    @Autowired private HistorialTareaRepository historialRepository;
    @Autowired private ObservacionRepository observacionRepository;
    @Autowired private EntityManager entityManager;

    @Test
    @Transactional
    @Rollback
    void registraConsultaYConservaEstadoEHistorial() {
        Usuario coordinador = activos("COORDINADOR").stream().findFirst().orElseThrow();
        List<Usuario> colaboradores = activos("COLABORADOR");
        assertTrue(colaboradores.size() >= 2, "Se requieren dos colaboradores activos.");
        Usuario colaborador = colaboradores.get(0);
        Usuario ajeno = colaboradores.get(1);
        var prioridad = prioridadRepository.findAll().stream().findFirst().orElseThrow();

        Long id = tareaService.registrarTarea("PRUEBA HU-10", "Observaciones con rollback.",
                coordinador.getCorreo()).getIdTarea();
        tareaService.asignarTarea(id, colaborador.getIdUsuario(), prioridad.getIdPrioridad(),
                LocalDate.now().plusDays(7), coordinador.getCorreo());
        entityManager.flush();
        entityManager.clear();
        int historialInicial = historialRepository.findByTarea_IdTareaOrderByFechaEventoDescIdHistorialDesc(id).size();

        observacionService.registrar(id, "Primera observación", coordinador.getCorreo());
        observacionService.registrar(id, "  Segunda observación  ", colaborador.getCorreo());
        entityManager.flush();
        entityManager.clear();

        var resumen = observacionService.consultar(id, coordinador.getCorreo());
        assertTrue(resumen.puedeRegistrar());
        assertEquals(2, resumen.observaciones().size());
        var ultima = resumen.observaciones().get(0);
        assertEquals("Segunda observación", ultima.contenido());

        // Validar tipo de la observacion del colaborador
        assertEquals(TipoObservacion.GENERAL.name(), ultima.tipo());

        assertEquals("Colaborador", ultima.rol());
        assertEquals(colaborador.getNombres() + " " + colaborador.getApellidos(), ultima.autor());
        assertNotNull(ultima.fecha());
        assertTrue(ultima.id() > resumen.observaciones().get(1).id());
        assertEquals("Primera observación", resumen.observaciones().get(1).contenido());

        // Validar tipo de la observacion del coordinador
        assertEquals(TipoObservacion.GENERAL.name(),
                resumen.observaciones().get(1).tipo());

        assertEquals("Coordinador", resumen.observaciones().get(1).rol());
        assertEquals(resumen, observacionService.consultar(id, colaborador.getCorreo()));
        assertEquals(colaborador.getIdUsuario(), observacionRepository
                .findByTarea_IdTareaOrderByFechaRegistroDescIdObservacionDesc(id).get(0).getUsuario().getIdUsuario());
        assertEquals("Pendiente", tareaRepository.findByIdTarea(id).orElseThrow().getEstado().getNombre());
        assertEquals(historialInicial, historialRepository.findByTarea_IdTareaOrderByFechaEventoDescIdHistorialDesc(id).size());

        // El rechazo se verifica al final porque la transacción puede quedar marcada rollback-only.
        assertThrows(AccessDeniedException.class, () -> observacionService.consultar(id, ajeno.getCorreo()));
    }

    private List<Usuario> activos(String rol) {
        return usuarioRepository.findByRol_NombreOrderByApellidosAsc(rol).stream()
                .filter(u -> Boolean.TRUE.equals(u.getActivo())).toList();
    }
}
