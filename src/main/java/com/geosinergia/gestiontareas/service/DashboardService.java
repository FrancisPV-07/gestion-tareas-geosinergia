package com.geosinergia.gestiontareas.service;

import java.time.LocalDate;
import java.util.List;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.geosinergia.gestiontareas.dto.IndicadoresGeneralesDashboard;
import com.geosinergia.gestiontareas.entity.Tarea;
import com.geosinergia.gestiontareas.service.PlazoTareaService.Vencimiento;
import com.geosinergia.gestiontareas.dto.ResumenDashboard;
import com.geosinergia.gestiontareas.dto.ResumenDashboard.Distribucion;
import com.geosinergia.gestiontareas.entity.EstadoTarea;
import com.geosinergia.gestiontareas.entity.Prioridad;
import com.geosinergia.gestiontareas.dto.ResumenDashboard.ResumenColaborador;
import com.geosinergia.gestiontareas.entity.Usuario;

@Service
public class DashboardService {

    private static final List<String> ORDEN_ESTADOS = List.of(
            "Pendiente",
            "En proceso",
            "En revisión",
            "Completada",
            "Cancelada");

    private static final List<String> ORDEN_PRIORIDADES = List.of(
            "Alta",
            "Media",
            "Baja",
            "Sin prioridad");

    private final TareaService tareaService;
    private final PlazoTareaService plazoTareaService;

    public DashboardService(
            TareaService tareaService,
            PlazoTareaService plazoTareaService) {

        this.tareaService = tareaService;
        this.plazoTareaService = plazoTareaService;
    }

    // ==========================================
    // HU-13: INDICADORES GENERALES DEL DASHBOARD
    // ==========================================

    @Transactional(readOnly = true)
    public IndicadoresGeneralesDashboard obtenerIndicadoresGenerales() {

        List<Tarea> tareas = tareaService.listarTareasRegistradas();

        LocalDate hoy = plazoTareaService.obtenerFechaActual();

        return calcularIndicadoresGenerales(tareas, hoy);
    }

    private IndicadoresGeneralesDashboard calcularIndicadoresGenerales(
            List<Tarea> tareas,
            LocalDate hoy) {

        long tareasActivas = 0;
        long tareasCompletadas = 0;
        long tareasCanceladas = 0;
        long tareasVencidas = 0;
        long tareasProximasAVencer = 0;
        long tareasSinAsignar = 0;

        for (Tarea tarea : tareas) {

            // Clasificar las tareas según su estado.

            String nombreEstado = tarea.getEstado().getNombre();

            if (!Boolean.TRUE.equals(tarea.getEstado().getEsFinal())) {
                tareasActivas++;
            }

            if ("Completada".equals(nombreEstado)) {
                tareasCompletadas++;
            }

            if ("Cancelada".equals(nombreEstado)) {
                tareasCanceladas++;
            }

            // Identificar las tareas sin responsable.

            if (tarea.getResponsable() == null) {
                tareasSinAsignar++;
            }

            // Reutilizar las reglas de vencimiento de HU-12.

            Vencimiento vencimiento = plazoTareaService
                    .clasificarVencimiento(tarea, hoy);

            if (vencimiento == Vencimiento.VENCIDA) {
                tareasVencidas++;
            }

            if (vencimiento == Vencimiento.PROXIMA_A_VENCER) {
                tareasProximasAVencer++;
            }
        }

        return new IndicadoresGeneralesDashboard(
                tareas.size(),
                tareasActivas,
                tareasCompletadas,
                tareasCanceladas,
                tareasVencidas,
                tareasProximasAVencer,
                tareasSinAsignar);
    }

    // ==========================================
    // HU-13: RESUMEN GENERAL DEL DASHBOARD
    // ==========================================

    @Transactional(readOnly = true)
    public ResumenDashboard obtenerResumenDashboard() {

        List<Tarea> tareas = tareaService.listarTareasRegistradas();

        LocalDate hoy = plazoTareaService.obtenerFechaActual();

        return new ResumenDashboard(

                calcularIndicadoresGenerales(tareas, hoy),

                calcularDistribucionPorEstado(tareas),

                calcularCumplimiento(tareas),

                calcularDistribucionPorPrioridad(tareas),

                calcularResumenPorColaborador(tareas, hoy));
    }
    // ==========================================
    // HU-13: DISTRIBUCION POR ESTADO
    // ==========================================

    private List<Distribucion> calcularDistribucionPorEstado(
            List<Tarea> tareas) {

        List<EstadoTarea> estados = tareaService.listarEstadosParaFiltro();

        Map<Long, Long> cantidades = new HashMap<>();

        // Contabilizar las tareas por estado.

        for (Tarea tarea : tareas) {

            Long idEstado = tarea.getEstado().getIdEstado();

            cantidades.merge(idEstado, 1L, Long::sum);
        }

        // Construir la distribución incluyendo estados sin tareas.

        return estados.stream()

                .map(estado -> new Distribucion(
                        estado.getIdEstado(),
                        estado.getNombre(),
                        cantidades.getOrDefault(
                                estado.getIdEstado(), 0L)))

                .sorted(Comparator.comparingInt(
                        indicador -> obtenerOrdenCategoria(
                                indicador.nombre(), ORDEN_ESTADOS)))

                .toList();
    }

    // ==========================================
    // HU-13: CUMPLIMIENTO DE PLAZOS
    // ==========================================

    private ResumenDashboard.Cumplimiento calcularCumplimiento(
            List<Tarea> tareas) {

        // Seleccionar las tareas completadas con fecha límite.

        List<Tarea> completadasConPlazo = tareas.stream()

                .filter(tarea -> "Completada".equals(
                        tarea.getEstado().getNombre()))

                .filter(tarea -> tarea.getFechaLimite() != null)

                .toList();

        // Consultar las fechas de finalización por lotes.

        List<Long> idsTarea = completadasConPlazo.stream()

                .map(Tarea::getIdTarea)

                .toList();

        Map<Long, LocalDate> fechasFinalizacion = idsTarea.isEmpty()
                ? Map.of()
                : plazoTareaService
                        .obtenerFechasFinalizacion(idsTarea);

        long aTiempo = 0;
        long fueraDePlazo = 0;

        // Reutilizar las reglas de cumplimiento de HU-12.

        for (Tarea tarea : completadasConPlazo) {

            PlazoTareaService.Cumplimiento cumplimiento = plazoTareaService.clasificarCumplimiento(
                    tarea,
                    fechasFinalizacion.get(
                            tarea.getIdTarea()));

            if (cumplimiento == PlazoTareaService.Cumplimiento.A_TIEMPO) {

                aTiempo++;
            }

            if (cumplimiento == PlazoTareaService.Cumplimiento.FUERA_DE_PLAZO) {

                fueraDePlazo++;
            }
        }

        long totalEvaluables = aTiempo + fueraDePlazo;

        // Calcular el porcentaje solo si existen datos evaluables.

        Double porcentaje = totalEvaluables == 0
                ? null
                : (aTiempo * 100.0) / totalEvaluables;

        return new ResumenDashboard.Cumplimiento(
                aTiempo,
                fueraDePlazo,
                totalEvaluables,
                porcentaje);
    }

    // ==========================================
    // HU-13: DISTRIBUCION POR PRIORIDAD
    // ==========================================

    private List<Distribucion> calcularDistribucionPorPrioridad(
            List<Tarea> tareas) {

        List<Prioridad> prioridades = tareaService.listarPrioridades();

        Map<Long, Long> cantidades = new HashMap<>();

        long sinPrioridad = 0;

        // Contabilizar las tareas por prioridad.

        for (Tarea tarea : tareas) {

            if (tarea.getPrioridad() == null) {

                sinPrioridad++;

            } else {

                Long idPrioridad = tarea.getPrioridad().getIdPrioridad();

                cantidades.merge(idPrioridad, 1L, Long::sum);
            }
        }

        // Construir la distribución incluyendo prioridades sin tareas.

        List<Distribucion> distribucion = new ArrayList<>();

        for (Prioridad prioridad : prioridades) {

            distribucion.add(new Distribucion(

                    prioridad.getIdPrioridad(),

                    prioridad.getNombre(),

                    cantidades.getOrDefault(
                            prioridad.getIdPrioridad(), 0L)));
        }

        // Incorporar las tareas que no tienen prioridad.

        distribucion.add(new Distribucion(
                0L,
                "Sin prioridad",
                sinPrioridad));

        distribucion.sort(Comparator.comparingInt(
                indicador -> obtenerOrdenCategoria(
                        indicador.nombre(), ORDEN_PRIORIDADES)));

        return List.copyOf(distribucion);
    }

    // ==========================================
    // HU-13: RESUMEN POR COLABORADOR
    // ==========================================

    private List<ResumenColaborador> calcularResumenPorColaborador(
            List<Tarea> tareas,
            LocalDate hoy) {

        List<Usuario> colaboradores = tareaService.listarColaboradoresParaFiltro();

        Map<Long, ContadoresColaborador> contadores = new HashMap<>();

        // Inicializar los contadores de todos los colaboradores.

        for (Usuario colaborador : colaboradores) {

            contadores.put(
                    colaborador.getIdUsuario(),
                    new ContadoresColaborador());
        }

        // Agrupar las tareas por su responsable actual.

        for (Tarea tarea : tareas) {

            if (tarea.getResponsable() == null) {
                continue;
            }

            Long idResponsable = tarea.getResponsable().getIdUsuario();

            ContadoresColaborador contador = contadores.get(idResponsable);

            if (contador == null) {
                continue;
            }

            // Contabilizar las tareas activas.

            if (!Boolean.TRUE.equals(
                    tarea.getEstado().getEsFinal())) {

                contador.activas++;
            }

            // Contabilizar las tareas completadas.

            if ("Completada".equals(
                    tarea.getEstado().getNombre())) {

                contador.completadas++;
            }

            // Reutilizar las reglas de vencimiento de HU-12.

            Vencimiento vencimiento = plazoTareaService
                    .clasificarVencimiento(tarea, hoy);

            if (vencimiento == Vencimiento.VENCIDA) {

                contador.vencidas++;
            }

            if (vencimiento == Vencimiento.PROXIMA_A_VENCER) {

                contador.proximas++;
            }
        }

        // Construir el resumen de cada colaborador.

        return colaboradores.stream()

                .sorted(Comparator
                        .comparing(
                                Usuario::getApellidos,
                                String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(
                                Usuario::getNombres,
                                String.CASE_INSENSITIVE_ORDER))

                .map(colaborador -> {

                    ContadoresColaborador contador = contadores.get(
                            colaborador.getIdUsuario());

                    return new ResumenColaborador(

                            colaborador.getIdUsuario(),

                            colaborador.getNombres()
                                    + " "
                                    + colaborador.getApellidos(),

                            Boolean.TRUE.equals(
                                    colaborador.getActivo()),

                            contador.activas,

                            contador.vencidas,

                            contador.proximas,

                            contador.completadas);
                })

                .toList();
    }

    private int obtenerOrdenCategoria(
            String nombre,
            List<String> orden) {

        int posicion = orden.indexOf(nombre);

        return posicion >= 0
                ? posicion
                : orden.size();
    }

    // Contadores internos para agrupar tareas por colaborador.

    private static class ContadoresColaborador {

        private long activas;
        private long vencidas;
        private long proximas;
        private long completadas;
    }
}
