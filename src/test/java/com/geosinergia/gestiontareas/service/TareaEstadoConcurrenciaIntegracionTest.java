package com.geosinergia.gestiontareas.service;

import static org.junit.jupiter.api.Assertions.*;
import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static java.util.concurrent.TimeUnit.SECONDS;

import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.geosinergia.gestiontareas.entity.*;
import com.geosinergia.gestiontareas.repository.*;

import jakarta.persistence.EntityManager;

@SpringBootTest
class TareaEstadoConcurrenciaIntegracionTest {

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

    @Test
    void dosSolicitudesDeInicioSoloGeneranUnCambioDeEstado() throws Exception {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);

        // Preparacion confirmada en una transaccion independiente.
        DatosPrueba datos = tx.execute(status -> {
            Usuario coordinador = usuarioRepository
                    .findByRol_NombreOrderByApellidosAsc("COORDINADOR")
                    .stream()
                    .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                    .findFirst().orElseThrow();

            Usuario colaborador = usuarioRepository
                    .findByRol_NombreOrderByApellidosAsc("COLABORADOR")
                    .stream()
                    .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                    .findFirst().orElseThrow();

            Prioridad prioridad = prioridadRepository.findAll()
                    .stream().findFirst().orElseThrow();

            Tarea tarea = tareaService.registrarTarea(
                    "PRUEBA HU-09 - CONCURRENCIA",
                    "Validar dos solicitudes simultaneas de inicio.",
                    coordinador.getCorreo());

            tareaService.asignarTarea(
                    tarea.getIdTarea(), colaborador.getIdUsuario(),
                    prioridad.getIdPrioridad(), LocalDate.now().plusDays(14),
                    coordinador.getCorreo());

            entityManager.flush();

            int cantidad = historialRepository
                    .findByTarea_IdTareaOrderByFechaEventoDescIdHistorialDesc(
                            tarea.getIdTarea()).size();

            return new DatosPrueba(tarea.getIdTarea(), colaborador.getIdUsuario(),
                    colaborador.getCorreo(), cantidad);
        });
        assertNotNull(datos);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch primeraPreparada = new CountDownLatch(1);
        CountDownLatch segundaIniciada = new CountDownLatch(1);
        CountDownLatch permitirCommit = new CountDownLatch(1);

        try {
            // Primera solicitud: conservar la transaccion abierta y el bloqueo.
            Future<?> primera = executor.submit(() -> tx.executeWithoutResult(status -> {
                tareaService.iniciarTarea(datos.idTarea(), datos.correo());
                entityManager.flush();
                primeraPreparada.countDown();
                esperar(permitirCommit);
            }));

            assertTrue(primeraPreparada.await(15, SECONDS),
                    "La primera solicitud no completo su escritura inicial.");

            // Segunda solicitud: transaccion independiente, misma tarea.
            Future<Tarea> segunda = executor.submit(() -> {
                segundaIniciada.countDown();
                return tareaService.iniciarTarea(datos.idTarea(), datos.correo());
            });

            assertTrue(segundaIniciada.await(10, SECONDS));

            // La segunda no debe terminar mientras la primera no confirme.
            assertThrows(TimeoutException.class,
                    () -> segunda.get(500, MILLISECONDS));

            permitirCommit.countDown();
            primera.get(20, SECONDS);

            // Al liberarse el bloqueo, la segunda debe leer En proceso y fallar.
            ExecutionException error = assertThrows(ExecutionException.class,
                    () -> segunda.get(20, SECONDS));

            assertInstanceOf(IllegalArgumentException.class, error.getCause());
            assertEquals("El estado actual no permite iniciar la tarea.",
                    error.getCause().getMessage());

            // Verificar estado y auditoria desde una transaccion nueva.
            tx.executeWithoutResult(status -> {
                Tarea tarea = tareaRepository.findByIdTarea(datos.idTarea())
                        .orElseThrow();
                assertEquals("En proceso", tarea.getEstado().getNombre());
                assertEquals(datos.idColaborador(), tarea.getResponsable().getIdUsuario());

                var historial = historialRepository
                        .findByTarea_IdTareaOrderByFechaEventoDescIdHistorialDesc(
                                datos.idTarea());

                assertEquals(datos.cantidadHistorial() + 1, historial.size());
                assertEquals(1L, historial.stream()
                        .filter(h -> "CAMBIO_ESTADO".equals(h.getTipoEvento()))
                        .count());

                HistorialTarea evento = historial.get(0);
                assertEquals("CAMBIO_ESTADO", evento.getTipoEvento());
                assertEquals(datos.idColaborador(), evento.getUsuarioActor().getIdUsuario());
                assertEquals(Map.of("estado", "Pendiente"), evento.getValorAnterior());
                assertEquals(Map.of("estado", "En proceso"), evento.getValorNuevo());
                assertNull(evento.getMotivo());
            });
        } finally {
            permitirCommit.countDown();
            executor.shutdown();
            if (!executor.awaitTermination(30, SECONDS)) {
                executor.shutdownNow();
                assertTrue(executor.awaitTermination(30, SECONDS),
                        "Las solicitudes no terminaron; revisar la tarea temporal antes de limpiar.");
            }

            // Eliminar unicamente la tarea temporal y sus eventos, por ID.
            tx.executeWithoutResult(status -> {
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

    private static void esperar(CountDownLatch latch) {
        try {
            if (!latch.await(30, SECONDS)) {
                throw new IllegalStateException("Tiempo de espera de la prueba agotado.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Prueba interrumpida.", e);
        }
    }

    private record DatosPrueba(Long idTarea, Long idColaborador,
            String correo, int cantidadHistorial) {}
}
