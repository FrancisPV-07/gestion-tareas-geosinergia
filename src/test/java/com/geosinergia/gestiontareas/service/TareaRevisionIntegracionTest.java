package com.geosinergia.gestiontareas.service;

import static org.junit.jupiter.api.Assertions.*;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.Rollback;
import org.springframework.transaction.annotation.Transactional;
import com.geosinergia.gestiontareas.entity.*;
import com.geosinergia.gestiontareas.repository.*;
import jakarta.persistence.EntityManager;

@SpringBootTest
class TareaRevisionIntegracionTest {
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
    private ObservacionRepository observacionRepository;
    @Autowired
    private EntityManager entityManager;

    @Test
    @Transactional
    @Rollback
    void flujoCompletoConDevolucionYReenvio() {
        Usuario coordinador = usuarioActivo("COORDINADOR");
        Usuario colaborador = usuarioActivo("COLABORADOR");
        Long idPrioridad = prioridadRepository.findAll().stream().findFirst().orElseThrow().getIdPrioridad();
        Long idCoord = coordinador.getIdUsuario();
        Long idColab = colaborador.getIdUsuario();
        String correoCoord = coordinador.getCorreo();
        String correoColab = colaborador.getCorreo();
        LocalDate limite = LocalDate.now().plusDays(14);
        Long id = tareaService.registrarTarea("PRUEBA HU-09 - REVISION COMPLETA", "Temporal", correoCoord).getIdTarea();
        tareaService.asignarTarea(id, idColab, idPrioridad, limite, correoCoord);
        verificarEstado(id, "Pendiente");
        int inicial = historialRepository.findByTarea_IdTareaOrderByFechaEventoDescIdHistorialDesc(id).size();
        tareaService.iniciarTarea(id, correoColab);
        verificarEstado(id, "En proceso");
        tareaService.enviarTareaRevision(id, correoColab);
        verificarEstado(id, "En revisión");

        tareaService.devolverTarea(id, "Corregir informe", correoCoord);
        verificarEstado(id, "En proceso");

        List<Observacion> obs = observacionRepository
                .findByTarea_IdTareaOrderByFechaRegistroDescIdObservacionDesc(id);

        assertEquals(1, obs.size());
        assertEquals("Corregir informe", obs.get(0).getContenido());

        // Validar persistencia del tipo de observacion
        assertEquals(TipoObservacion.DEVOLUCION,
                obs.get(0).getTipoObservacion());

        assertEquals(idCoord, obs.get(0).getUsuario().getIdUsuario());
        assertNotNull(obs.get(0).getFechaRegistro());

        tareaService.enviarTareaRevision(id, correoColab);
        verificarEstado(id, "En revisión");
        tareaService.aprobarTarea(id, correoCoord);
        verificarEstado(id, "Completada");
        Tarea finalizada = tareaRepository.findByIdTarea(id).orElseThrow();
        assertEquals(idColab, finalizada.getResponsable().getIdUsuario());
        assertEquals(idCoord, finalizada.getCreador().getIdUsuario());
        assertEquals(idPrioridad, finalizada.getPrioridad().getIdPrioridad());
        assertEquals(limite, finalizada.getFechaLimite());
        List<HistorialTarea> eventos = historialRepository.findByTarea_IdTareaOrderByFechaEventoDescIdHistorialDesc(id);
        assertEquals(inicial + 5, eventos.size());
        verificarEvento(eventos.get(0), idCoord, "En revisión", "Completada", null);
        verificarEvento(eventos.get(1), idColab, "En proceso", "En revisión", null);
        verificarEvento(eventos.get(2), idCoord, "En revisión", "En proceso", "Corregir informe");
        verificarEvento(eventos.get(3), idColab, "En proceso", "En revisión", null);
        verificarEvento(eventos.get(4), idColab, "Pendiente", "En proceso", null);
        assertEquals(1, observacionRepository.findByTarea_IdTareaOrderByFechaRegistroDescIdObservacionDesc(id).size());
    }

    private Usuario usuarioActivo(String rol) {
        return usuarioRepository.findByRol_NombreOrderByApellidosAsc(rol).stream()
                .filter(u -> Boolean.TRUE.equals(u.getActivo())).findFirst().orElseThrow();
    }

    private void verificarEstado(Long id, String estado) {
        entityManager.flush();
        entityManager.clear();
        assertEquals(estado, tareaRepository.findByIdTarea(id).orElseThrow().getEstado().getNombre());
    }

    private void verificarEvento(HistorialTarea e, Long actor, String origen, String destino, String motivo) {
        assertEquals("CAMBIO_ESTADO", e.getTipoEvento());
        assertEquals(actor, e.getUsuarioActor().getIdUsuario());
        assertEquals(Map.of("estado", origen), e.getValorAnterior());
        assertEquals(Map.of("estado", destino), e.getValorNuevo());
        assertEquals(motivo, e.getMotivo());
    }
}
