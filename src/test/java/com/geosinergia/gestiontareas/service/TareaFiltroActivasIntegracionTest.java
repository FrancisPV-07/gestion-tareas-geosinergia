package com.geosinergia.gestiontareas.service;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import com.geosinergia.gestiontareas.entity.EstadoTarea;
import com.geosinergia.gestiontareas.entity.Tarea;
import com.geosinergia.gestiontareas.entity.Usuario;
import com.geosinergia.gestiontareas.repository.EstadoTareaRepository;
import com.geosinergia.gestiontareas.repository.TareaRepository;
import com.geosinergia.gestiontareas.repository.UsuarioRepository;

@SpringBootTest
@Transactional
class TareaFiltroActivasIntegracionTest {

    @Autowired
    private TareaService tareaService;

    @Autowired
    private TareaRepository tareaRepository;

    @Autowired
    private EstadoTareaRepository estadoTareaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PlazoTareaService plazoTareaService;

    // ==========================================
    // HU-13: FILTRAR TAREAS ACTIVAS Y PAGINAR
    // ==========================================

    @Test
    void debeFiltrarUnicamenteTareasActivasYPaginar() {

        String prefijo = "TEST-ACTIVAS-" + UUID.randomUUID();

        Usuario creador = obtenerCoordinador();

        EstadoTarea pendiente = obtenerEstado("Pendiente");

        EstadoTarea enProceso = obtenerEstado("En proceso");

        EstadoTarea enRevision = obtenerEstado("En revisión");

        EstadoTarea completada = obtenerEstado("Completada");

        EstadoTarea cancelada = obtenerEstado("Cancelada");

        // Crear once tareas activas.

        for (int i = 0; i < 11; i++) {

            EstadoTarea estado = switch (i % 3) {

                case 0 -> pendiente;
                case 1 -> enProceso;
                default -> enRevision;
            };

            crearTarea(
                    prefijo + "-" + i,
                    estado,
                    creador,
                    null);
        }

        // Crear dos tareas en estados finales.

        crearTarea(
                prefijo + "-completada",
                completada,
                creador,
                null);

        crearTarea(
                prefijo + "-cancelada",
                cancelada,
                creador,
                null);

        tareaRepository.flush();

        // Consultar primera página.

        var primeraPagina = tareaService.consultarTareasFiltradas(
                prefijo,
                null,
                0L,
                null,
                null,
                null,
                0);

        assertEquals(11L, primeraPagina.getTotalElements());
        assertEquals(2, primeraPagina.getTotalPages());
        assertEquals(10, primeraPagina.getNumberOfElements());

        assertTrue(primeraPagina.getContent()
                .stream()
                .allMatch(tarea -> Boolean.FALSE.equals(
                        tarea.getEstado().getEsFinal())));

        // Consultar segunda página.

        var segundaPagina = tareaService.consultarTareasFiltradas(
                prefijo,
                null,
                0L,
                null,
                null,
                null,
                1);

        assertEquals(11L, segundaPagina.getTotalElements());
        assertEquals(1, segundaPagina.getNumberOfElements());

        assertTrue(segundaPagina.getContent()
                .stream()
                .allMatch(tarea -> Boolean.FALSE.equals(
                        tarea.getEstado().getEsFinal())));

        assertFalse(primeraPagina.getContent()
                .stream()
                .anyMatch(tarea -> tarea.getIdTarea().equals(
                        segundaPagina.getContent()
                                .get(0).getIdTarea())));
    }

    // ==========================================
    // HU-13: COMBINAR ACTIVAS CON VENCIMIENTO
    // ==========================================

    @Test
    void debeCombinarFiltroActivasConVencimiento() {

        String prefijo = "TEST-VENCIDAS-" + UUID.randomUUID();

        Usuario creador = obtenerCoordinador();

        LocalDate hoy = plazoTareaService.obtenerFechaActual();

        EstadoTarea pendiente = obtenerEstado("Pendiente");

        EstadoTarea completada = obtenerEstado("Completada");

        EstadoTarea cancelada = obtenerEstado("Cancelada");

        Tarea vencida = crearTarea(
                prefijo + "-vencida",
                pendiente,
                creador,
                hoy.minusDays(2));

        crearTarea(
                prefijo + "-vigente",
                pendiente,
                creador,
                hoy.plusDays(10));

        crearTarea(
                prefijo + "-sin-fecha",
                pendiente,
                creador,
                null);

        crearTarea(
                prefijo + "-completada",
                completada,
                creador,
                hoy.minusDays(2));

        crearTarea(
                prefijo + "-cancelada",
                cancelada,
                creador,
                hoy.minusDays(2));

        tareaRepository.flush();

        var resultados = tareaService.consultarTareasFiltradas(
                prefijo,
                null,
                0L,
                null,
                null,
                null,
                "VENCIDA",
                0);

        assertEquals(1L, resultados.getTotalElements());

        assertEquals(
                vencida.getIdTarea(),
                resultados.getContent().get(0).getIdTarea());
    }

    // ==========================================
    // HU-13: VALIDAR IDENTIFICADOR DE ESTADO
    // ==========================================

    @Test
    void debeRechazarIdentificadorDeEstadoNegativo() {

        IllegalArgumentException excepcion = assertThrows(
                IllegalArgumentException.class,

                () -> tareaService.consultarTareasFiltradas(
                        null,
                        null,
                        -1L,
                        null,
                        null,
                        null,
                        0));

        assertEquals(
                "El estado seleccionado no es válido.",
                excepcion.getMessage());
    }

    // ==========================================
    // METODOS AUXILIARES
    // ==========================================

    private Usuario obtenerCoordinador() {

        return usuarioRepository
                .findByRol_NombreOrderByApellidosAsc("COORDINADOR")
                .stream()
                .filter(usuario -> Boolean.TRUE.equals(
                        usuario.getActivo()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No existe un coordinador activo."));
    }

    private EstadoTarea obtenerEstado(String nombre) {

        return estadoTareaRepository.findAll()
                .stream()
                .filter(estado -> nombre.equals(estado.getNombre()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No existe el estado " + nombre));
    }

    private Tarea crearTarea(
            String titulo,
            EstadoTarea estado,
            Usuario creador,
            LocalDate fechaLimite) {

        Tarea tarea = new Tarea();

        tarea.setTitulo(titulo);
        tarea.setDescripcion("Registro temporal de prueba HU-13.");
        tarea.setEstado(estado);
        tarea.setCreador(creador);
        tarea.setFechaLimite(fechaLimite);

        return tareaRepository.save(tarea);
    }
}
