package com.geosinergia.gestiontareas.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.util.AopTestUtils;

import com.geosinergia.gestiontareas.entity.*;
import com.geosinergia.gestiontareas.repository.*;

import jakarta.persistence.EntityManager;

@SpringBootTest
class TareaEstadoAtomicidadIntegracionTest {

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
    private PlatformTransactionManager transactionManager;

    @Autowired
    private EntityManager entityManager;

    @MockitoSpyBean
    private HistorialTareaService historialTareaService;

    // ==========================================
    // HU-09: ATOMICIDAD - INICIAR TAREA
    // ==========================================

    @Test
    void falloEnHistorialRevierteCambioDeEstado() {

        TransactionTemplate transaccion =
                new TransactionTemplate(transactionManager);

        // 1. Preparar tarea temporal
        DatosPrueba datos = transaccion.execute(status -> {

            Usuario coordinador = usuarioRepository
                    .findByRol_NombreOrderByApellidosAsc(
                            "COORDINADOR")
                    .stream()
                    .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                    .findFirst()
                    .orElseThrow();

            Usuario colaborador = usuarioRepository
                    .findByRol_NombreOrderByApellidosAsc(
                            "COLABORADOR")
                    .stream()
                    .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                    .findFirst()
                    .orElseThrow();

            Prioridad prioridad = prioridadRepository
                    .findAll()
                    .stream()
                    .findFirst()
                    .orElseThrow();

            Tarea tarea = tareaService.registrarTarea(
                    "PRUEBA HU-09 - ATOMICIDAD",
                    "Tarea temporal para validar rollback.",
                    coordinador.getCorreo());

            Long idTarea = tarea.getIdTarea();

            tareaService.asignarTarea(
                    idTarea,
                    colaborador.getIdUsuario(),
                    prioridad.getIdPrioridad(),
                    LocalDate.now().plusDays(14),
                    coordinador.getCorreo());

            entityManager.flush();

            int cantidadHistorial = historialRepository
                    .findByTarea_IdTareaOrderByFechaEventoDescIdHistorialDesc(
                            idTarea)
                    .size();

            return new DatosPrueba(
                    idTarea,
                    colaborador.getCorreo(),
                    cantidadHistorial);
        });

        assertNotNull(datos);

        try {

            // 2. Simular fallo en el registro del historial
            HistorialTareaService historialSpy =
                    AopTestUtils.getUltimateTargetObject(
                            historialTareaService);

            doAnswer(invocation -> {

                // Forzar escritura del cambio de estado
                entityManager.flush();

                throw new IllegalStateException(
                        "Fallo simulado al registrar historial.");

            }).when(historialSpy)
                    .registrarEvento(
                            any(Tarea.class),
                            any(Usuario.class),
                            eq("CAMBIO_ESTADO"),
                            anyMap(),
                            anyMap(),
                            isNull());

            // 3. Intentar iniciar tarea
            IllegalStateException excepcion = assertThrows(
                    IllegalStateException.class,
                    () -> tareaService.iniciarTarea(
                            datos.idTarea(),
                            datos.correoColaborador()));

            assertEquals(
                    "Fallo simulado al registrar historial.",
                    excepcion.getMessage());

            // 4. Consultar datos en una nueva transaccion
            transaccion.executeWithoutResult(status -> {

                entityManager.clear();

                Tarea tarea = tareaRepository
                        .findByIdTarea(datos.idTarea())
                        .orElseThrow();

                // El estado debe continuar siendo Pendiente
                assertEquals(
                        "Pendiente",
                        tarea.getEstado().getNombre());

                var historial = historialRepository
                        .findByTarea_IdTareaOrderByFechaEventoDescIdHistorialDesc(
                                datos.idTarea());

                // No debe existir un evento adicional
                assertEquals(
                        datos.cantidadHistorial(),
                        historial.size());

                assertFalse(
                        historial.stream()
                                .anyMatch(h ->
                                        "CAMBIO_ESTADO".equals(
                                                h.getTipoEvento())));
            });

        } finally {

            // 5. Eliminar exclusivamente los datos de prueba
            transaccion.executeWithoutResult(status -> {

                var historial = historialRepository
                        .findByTarea_IdTareaOrderByFechaEventoDescIdHistorialDesc(
                                datos.idTarea());

                historialRepository.deleteAll(historial);
                historialRepository.flush();

                tareaRepository.deleteById(datos.idTarea());
                tareaRepository.flush();
            });
        }
    }

    // Datos necesarios para identificar la tarea temporal
    private record DatosPrueba(
            Long idTarea,
            String correoColaborador,
            int cantidadHistorial) {
    }
}