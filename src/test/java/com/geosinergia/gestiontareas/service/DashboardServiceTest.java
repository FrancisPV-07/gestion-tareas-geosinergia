package com.geosinergia.gestiontareas.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

import com.geosinergia.gestiontareas.dto.IndicadoresGeneralesDashboard;
import com.geosinergia.gestiontareas.entity.EstadoTarea;
import com.geosinergia.gestiontareas.entity.Tarea;
import com.geosinergia.gestiontareas.entity.Usuario;
import com.geosinergia.gestiontareas.repository.HistorialTareaRepository;
import com.geosinergia.gestiontareas.dto.ResumenDashboard;
import com.geosinergia.gestiontareas.dto.ResumenDashboard.Distribucion;
import com.geosinergia.gestiontareas.entity.Prioridad;
import com.geosinergia.gestiontareas.dto.ResumenDashboard.ResumenColaborador;

class DashboardServiceTest {

    private TareaService tareaService;
    private PlazoTareaService plazoTareaService;
    private DashboardService dashboardService;

    private final LocalDate hoy = LocalDate.of(2026, 12, 9);

    @BeforeEach
    void setUp() {

        tareaService = mock(TareaService.class);

        HistorialTareaRepository historialRepository = mock(HistorialTareaRepository.class);

        plazoTareaService = spy(
                new PlazoTareaService(historialRepository));

        doReturn(hoy)
                .when(plazoTareaService)
                .obtenerFechaActual();

        dashboardService = new DashboardService(
                tareaService,
                plazoTareaService);
    }

    // HU-13: Calcular los indicadores generales.

    @Test
    void debeCalcularIndicadoresGeneralesCorrectamente() {

        List<Tarea> tareas = List.of(

                crearTarea("Pendiente",
                        false, null, false),

                crearTarea("En proceso",
                        false, hoy.minusDays(1), true),

                crearTarea("En proceso",
                        false, hoy, true),

                crearTarea("En revisión",
                        false, hoy.plusDays(1), true),

                crearTarea("En revisión",
                        false, hoy.plusDays(2), true),

                crearTarea("En revisión",
                        false, hoy.plusDays(3), true),

                crearTarea("Pendiente",
                        false, hoy.plusDays(4), true),

                crearTarea("Completada",
                        true, hoy.minusDays(1), true),

                crearTarea("Cancelada",
                        true, hoy.minusDays(1), false));

        when(tareaService.listarTareasRegistradas())
                .thenReturn(tareas);

        IndicadoresGeneralesDashboard resultado = dashboardService.obtenerIndicadoresGenerales();

        assertEquals(9L, resultado.totalTareas());
        assertEquals(7L, resultado.tareasActivas());
        assertEquals(1L, resultado.tareasCompletadas());
        assertEquals(1L, resultado.tareasCanceladas());
        assertEquals(1L, resultado.tareasVencidas());
        assertEquals(4L, resultado.tareasProximasAVencer());
        assertEquals(2L, resultado.tareasSinAsignar());

        verify(tareaService, times(1))
                .listarTareasRegistradas();

        verify(plazoTareaService, times(1))
                .obtenerFechaActual();
    }

    // HU-13: Dashboard sin tareas registradas.

    @Test
    void debeDevolverIndicadoresEnCeroCuandoNoHayTareas() {

        when(tareaService.listarTareasRegistradas())
                .thenReturn(List.of());

        IndicadoresGeneralesDashboard resultado = dashboardService.obtenerIndicadoresGenerales();

        assertEquals(0L, resultado.totalTareas());
        assertEquals(0L, resultado.tareasActivas());
        assertEquals(0L, resultado.tareasCompletadas());
        assertEquals(0L, resultado.tareasCanceladas());
        assertEquals(0L, resultado.tareasVencidas());
        assertEquals(0L, resultado.tareasProximasAVencer());
        assertEquals(0L, resultado.tareasSinAsignar());
    }

    // HU-13: Distribución por estado, prioridad y cumplimiento.

    @Test
    void debeCalcularDistribucionesYCumplimientoCorrectamente() {

        prepararCatalogos();

        List<Tarea> tareas = List.of(

                crearTareaDashboard(
                        1L, 4L, "Completada", true,
                        hoy, 1L, "Alta"),

                crearTareaDashboard(
                        2L, 4L, "Completada", true,
                        hoy, 2L, "Media"),

                crearTareaDashboard(
                        3L, 4L, "Completada", true,
                        hoy, 1L, "Alta"),

                crearTareaDashboard(
                        4L, 4L, "Completada", true,
                        hoy, null, null),

                crearTareaDashboard(
                        5L, 4L, "Completada", true,
                        null, 2L, "Media"),

                crearTareaDashboard(
                        6L, 1L, "Pendiente", false,
                        hoy, 1L, "Alta"),

                crearTareaDashboard(
                        7L, 5L, "Cancelada", true,
                        hoy, null, null));

        when(tareaService.listarTareasRegistradas())
                .thenReturn(tareas);

        doReturn(Map.of(
                1L, hoy.minusDays(1),
                2L, hoy,
                3L, hoy.plusDays(1)))
                .when(plazoTareaService)
                .obtenerFechasFinalizacion(
                        List.of(1L, 2L, 3L, 4L));

        ResumenDashboard resultado = dashboardService.obtenerResumenDashboard();

        // Indicadores generales.

        assertEquals(7L,
                resultado.indicadoresGenerales().totalTareas());

        assertEquals(5L,
                resultado.indicadoresGenerales().tareasCompletadas());

        // Distribución por estado.

        assertEquals(
                List.of(
                        new Distribucion(1L, "Pendiente", 1L),
                        new Distribucion(2L, "En proceso", 0L),
                        new Distribucion(3L, "En revisión", 0L),
                        new Distribucion(4L, "Completada", 5L),
                        new Distribucion(5L, "Cancelada", 1L)),
                resultado.distribucionPorEstado());

        // Distribución por prioridad.

        assertEquals(
                List.of(
                        new Distribucion(1L, "Alta", 3L),
                        new Distribucion(2L, "Media", 2L),
                        new Distribucion(3L, "Baja", 0L),
                        new Distribucion(0L, "Sin prioridad", 2L)),
                resultado.distribucionPorPrioridad());

        // Cumplimiento de plazos.

        assertEquals(2L, resultado.cumplimiento().aTiempo());
        assertEquals(1L, resultado.cumplimiento().fueraDePlazo());
        assertEquals(3L, resultado.cumplimiento().totalEvaluables());

        assertEquals(
                200.0 / 3,
                resultado.cumplimiento().porcentaje(),
                0.0001);

        // Verificar la reutilización de las consultas.

        verify(tareaService, times(1))
                .listarTareasRegistradas();

        verify(plazoTareaService, times(1))
                .obtenerFechaActual();

        verify(plazoTareaService, times(1))
                .obtenerFechasFinalizacion(anyCollection());
    }

    // HU-13: Resumen estadístico sin tareas registradas.

    @Test
    void debeConservarCategoriasCuandoNoHayTareas() {

        prepararCatalogos();

        when(tareaService.listarTareasRegistradas())
                .thenReturn(List.of());

        ResumenDashboard resultado = dashboardService.obtenerResumenDashboard();

        assertEquals(0L,
                resultado.indicadoresGenerales().totalTareas());

        assertEquals(
                List.of(
                        new Distribucion(1L, "Pendiente", 0L),
                        new Distribucion(2L, "En proceso", 0L),
                        new Distribucion(3L, "En revisión", 0L),
                        new Distribucion(4L, "Completada", 0L),
                        new Distribucion(5L, "Cancelada", 0L)),
                resultado.distribucionPorEstado());

        assertEquals(
                List.of(
                        new Distribucion(1L, "Alta", 0L),
                        new Distribucion(2L, "Media", 0L),
                        new Distribucion(3L, "Baja", 0L),
                        new Distribucion(0L, "Sin prioridad", 0L)),
                resultado.distribucionPorPrioridad());

        assertEquals(0L, resultado.cumplimiento().aTiempo());
        assertEquals(0L, resultado.cumplimiento().fueraDePlazo());
        assertEquals(0L, resultado.cumplimiento().totalEvaluables());

        assertNull(resultado.cumplimiento().porcentaje());

        verify(plazoTareaService, never())
                .obtenerFechasFinalizacion(anyCollection());
    }

    // HU-13: Completadas sin evidencia suficiente.

    @Test
    void debeExcluirCompletadasNoEvaluablesDelPorcentaje() {

        prepararCatalogos();

        List<Tarea> tareas = List.of(

                crearTareaDashboard(
                        1L, 4L, "Completada", true,
                        hoy, 1L, "Alta"),

                crearTareaDashboard(
                        2L, 4L, "Completada", true,
                        null, 2L, "Media"));

        when(tareaService.listarTareasRegistradas())
                .thenReturn(tareas);

        doReturn(Map.<Long, LocalDate>of())
                .when(plazoTareaService)
                .obtenerFechasFinalizacion(List.of(1L));

        ResumenDashboard resultado = dashboardService.obtenerResumenDashboard();

        assertEquals(2L,
                resultado.indicadoresGenerales().tareasCompletadas());

        assertEquals(0L, resultado.cumplimiento().aTiempo());
        assertEquals(0L, resultado.cumplimiento().fueraDePlazo());
        assertEquals(0L, resultado.cumplimiento().totalEvaluables());

        assertNull(resultado.cumplimiento().porcentaje());

        verify(plazoTareaService, times(1))
                .obtenerFechasFinalizacion(List.of(1L));
    }

    // HU-13: Cumplimiento real del cero por ciento.

    @Test
    void debeMostrarCeroPorCientoCuandoTodasEstanFueraDePlazo() {

        prepararCatalogos();

        Tarea tarea = crearTareaDashboard(
                1L, 4L, "Completada", true,
                hoy, 1L, "Alta");

        when(tareaService.listarTareasRegistradas())
                .thenReturn(List.of(tarea));

        doReturn(Map.of(1L, hoy.plusDays(1)))
                .when(plazoTareaService)
                .obtenerFechasFinalizacion(List.of(1L));

        ResumenDashboard resultado = dashboardService.obtenerResumenDashboard();

        assertEquals(0L, resultado.cumplimiento().aTiempo());
        assertEquals(1L, resultado.cumplimiento().fueraDePlazo());
        assertEquals(1L, resultado.cumplimiento().totalEvaluables());

        assertEquals(
                0.0,
                resultado.cumplimiento().porcentaje(),
                0.0001);
    }

    // HU-13: Resumen de tareas por colaborador.

    @Test
    void debeCalcularResumenPorColaboradorCorrectamente() {

        prepararCatalogos();

        Usuario ana = crearColaborador(
                10L, "Ana", "García", true);

        Usuario luis = crearColaborador(
                20L, "Luis", "Mendoza", false);

        Usuario carlos = crearColaborador(
                30L, "Carlos", "Torres", true);

        // Colaboradores en orden diferente al esperado.

        when(tareaService.listarColaboradoresParaFiltro())
                .thenReturn(List.of(carlos, luis, ana));

        List<Tarea> tareas = List.of(

                crearTareaConResponsable(
                        1L, 1L, "Pendiente",
                        false, null, ana),

                crearTareaConResponsable(
                        2L, 2L, "En proceso",
                        false, hoy.minusDays(1), ana),

                crearTareaConResponsable(
                        3L, 3L, "En revisión",
                        false, hoy.plusDays(3), ana),

                crearTareaConResponsable(
                        4L, 4L, "Completada",
                        true, hoy.minusDays(1), ana),

                crearTareaConResponsable(
                        5L, 5L, "Cancelada",
                        true, hoy.minusDays(1), ana),

                crearTareaConResponsable(
                        6L, 2L, "En proceso",
                        false, hoy.plusDays(4), luis),

                crearTareaConResponsable(
                        7L, 2L, "En proceso",
                        false, hoy, luis),

                crearTareaConResponsable(
                        8L, 4L, "Completada",
                        true, hoy.minusDays(1), luis),

                crearTareaConResponsable(
                        9L, 1L, "Pendiente",
                        false, null, null));

        when(tareaService.listarTareasRegistradas())
                .thenReturn(tareas);

        doReturn(Map.of(
                4L, hoy.minusDays(1),
                8L, hoy))
                .when(plazoTareaService)
                .obtenerFechasFinalizacion(List.of(4L, 8L));

        ResumenDashboard resultado = dashboardService.obtenerResumenDashboard();

        // Verificar los indicadores generales.

        assertEquals(
                new IndicadoresGeneralesDashboard(
                        9L, 6L, 2L, 1L, 1L, 2L, 1L),
                resultado.indicadoresGenerales());

        // Verificar el resumen ordenado por colaborador.

        assertEquals(
                List.of(

                        new ResumenColaborador(
                                10L,
                                "Ana García",
                                true,
                                3L, 1L, 1L, 1L),

                        new ResumenColaborador(
                                20L,
                                "Luis Mendoza",
                                false,
                                2L, 0L, 1L, 1L),

                        new ResumenColaborador(
                                30L,
                                "Carlos Torres",
                                true,
                                0L, 0L, 0L, 0L)),
                resultado.resumenPorColaborador());

        // Verificar que no se repitan las consultas.

        verify(tareaService, times(1))
                .listarTareasRegistradas();

        verify(tareaService, times(1))
                .listarColaboradoresParaFiltro();

        verify(plazoTareaService, times(1))
                .obtenerFechaActual();

        verify(plazoTareaService, times(1))
                .obtenerFechasFinalizacion(anyCollection());
    }

    // HU-13: Colaboradores registrados sin tareas.

    @Test
    void debeMostrarColaboradoresSinTareasConIndicadoresEnCero() {

        prepararCatalogos();

        Usuario ana = crearColaborador(
                10L, "Ana", "García", true);

        Usuario luis = crearColaborador(
                20L, "Luis", "Mendoza", false);

        when(tareaService.listarColaboradoresParaFiltro())
                .thenReturn(List.of(luis, ana));

        when(tareaService.listarTareasRegistradas())
                .thenReturn(List.of());

        ResumenDashboard resultado = dashboardService.obtenerResumenDashboard();

        assertEquals(
                List.of(

                        new ResumenColaborador(
                                10L,
                                "Ana García",
                                true,
                                0L, 0L, 0L, 0L),

                        new ResumenColaborador(
                                20L,
                                "Luis Mendoza",
                                false,
                                0L, 0L, 0L, 0L)),
                resultado.resumenPorColaborador());

        assertEquals(0L,
                resultado.indicadoresGenerales().totalTareas());

        verify(plazoTareaService, never())
                .obtenerFechasFinalizacion(anyCollection());
    }

    // HU-13: Dashboard sin colaboradores registrados.

    @Test
    void debeDevolverResumenVacioCuandoNoHayColaboradores() {

        prepararCatalogos();

        when(tareaService.listarColaboradoresParaFiltro())
                .thenReturn(List.of());

        Tarea tarea = crearTareaConResponsable(
                1L, 1L, "Pendiente",
                false, null, null);

        when(tareaService.listarTareasRegistradas())
                .thenReturn(List.of(tarea));

        ResumenDashboard resultado = dashboardService.obtenerResumenDashboard();

        assertEquals(
                List.of(),
                resultado.resumenPorColaborador());

        assertEquals(1L,
                resultado.indicadoresGenerales().totalTareas());

        assertEquals(1L,
                resultado.indicadoresGenerales().tareasActivas());

        assertEquals(1L,
                resultado.indicadoresGenerales().tareasSinAsignar());
    }

    // Método auxiliar para construir tareas de prueba.

    private Tarea crearTarea(
            String nombreEstado,
            boolean esFinal,
            LocalDate fechaLimite,
            boolean asignada) {

        EstadoTarea estado = new EstadoTarea();

        estado.setNombre(nombreEstado);
        estado.setEsFinal(esFinal);

        Tarea tarea = new Tarea();

        tarea.setEstado(estado);
        tarea.setFechaLimite(fechaLimite);

        if (asignada) {
            tarea.setResponsable(mock(Usuario.class));
        }

        return tarea;
    }

    // Métodos auxiliares para las pruebas del bloque 3.2.

    private void prepararCatalogos() {

        // Catálogos simulados en orden diferente al prototipo.

        when(tareaService.listarEstadosParaFiltro())
                .thenReturn(List.of(
                        crearEstado(5L, "Cancelada", true),
                        crearEstado(3L, "En revisión", false),
                        crearEstado(1L, "Pendiente", false),
                        crearEstado(4L, "Completada", true),
                        crearEstado(2L, "En proceso", false)));

        when(tareaService.listarPrioridades())
                .thenReturn(List.of(
                        crearPrioridad(3L, "Baja"),
                        crearPrioridad(1L, "Alta"),
                        crearPrioridad(2L, "Media")));
    }

    private EstadoTarea crearEstado(
            Long id,
            String nombre,
            boolean esFinal) {

        EstadoTarea estado = new EstadoTarea();

        estado.setIdEstado(id);
        estado.setNombre(nombre);
        estado.setEsFinal(esFinal);

        return estado;
    }

    private Prioridad crearPrioridad(
            Long id,
            String nombre) {

        Prioridad prioridad = new Prioridad();

        prioridad.setIdPrioridad(id);
        prioridad.setNombre(nombre);

        return prioridad;
    }

    private Tarea crearTareaDashboard(
            Long idTarea,
            Long idEstado,
            String nombreEstado,
            boolean esFinal,
            LocalDate fechaLimite,
            Long idPrioridad,
            String nombrePrioridad) {

        Tarea tarea = new Tarea();

        tarea.setIdTarea(idTarea);

        tarea.setEstado(
                crearEstado(idEstado, nombreEstado, esFinal));

        tarea.setFechaLimite(fechaLimite);

        if (idPrioridad != null) {

            tarea.setPrioridad(
                    crearPrioridad(idPrioridad, nombrePrioridad));
        }

        return tarea;
    }

    // Métodos auxiliares para las pruebas del bloque 3.3.

    private Usuario crearColaborador(
            Long id,
            String nombres,
            String apellidos,
            boolean activo) {

        Usuario colaborador = new Usuario();

        colaborador.setIdUsuario(id);
        colaborador.setNombres(nombres);
        colaborador.setApellidos(apellidos);
        colaborador.setActivo(activo);

        return colaborador;
    }

    private Tarea crearTareaConResponsable(
            Long idTarea,
            Long idEstado,
            String nombreEstado,
            boolean esFinal,
            LocalDate fechaLimite,
            Usuario responsable) {

        Tarea tarea = crearTareaDashboard(
                idTarea,
                idEstado,
                nombreEstado,
                esFinal,
                fechaLimite,
                null,
                null);

        tarea.setResponsable(responsable);

        return tarea;
    }

}
