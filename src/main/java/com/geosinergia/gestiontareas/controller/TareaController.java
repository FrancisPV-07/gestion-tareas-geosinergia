
package com.geosinergia.gestiontareas.controller;

import java.util.NoSuchElementException;
import java.time.LocalDate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.geosinergia.gestiontareas.dto.AsignacionTareaForm;
import com.geosinergia.gestiontareas.dto.TareaForm;
import com.geosinergia.gestiontareas.dto.EdicionTareaForm;
import com.geosinergia.gestiontareas.service.TareaService;
import com.geosinergia.gestiontareas.service.HistorialConsultaService;
import com.geosinergia.gestiontareas.service.ObservacionService;
import com.geosinergia.gestiontareas.entity.Tarea;
import com.geosinergia.gestiontareas.service.PlazoTareaService;

import jakarta.validation.Valid;

import java.util.List;

@Controller
@RequestMapping("/tareas")
public class TareaController {

        private final TareaService tareaService;
        private final HistorialConsultaService historialConsultaService;
        private final ObservacionService observacionService;
        private final PlazoTareaService plazoTareaService;

        public TareaController(
                        TareaService tareaService,
                        HistorialConsultaService historialConsultaService,
                        ObservacionService observacionService,
                        PlazoTareaService plazoTareaService) {

                this.tareaService = tareaService;
                this.historialConsultaService = historialConsultaService;
                this.observacionService = observacionService;
                this.plazoTareaService = plazoTareaService;
        }

        // ==========================================
        // HU-04: MOSTRAR REGISTRO DE TAREA
        // ==========================================

        @GetMapping("/nueva")
        public String mostrarFormulario(Model model) {

                if (!model.containsAttribute("tareaForm")) {
                        model.addAttribute("tareaForm", new TareaForm());
                }

                return "tareas/registro";
        }

        // ==========================================
        // HU-04: REGISTRAR TAREA
        // ==========================================

        @PostMapping("/nueva")
        public String registrarTarea(
                        @Valid @ModelAttribute("tareaForm") TareaForm formulario,
                        BindingResult resultado,
                        Authentication authentication,
                        RedirectAttributes redirectAttributes) {

                if (resultado.hasErrors()) {
                        return "tareas/registro";
                }

                Tarea tareaRegistrada;

                try {

                        tareaRegistrada = tareaService.registrarTarea(
                                        formulario.getTitulo(),
                                        formulario.getDescripcion(),
                                        authentication.getName());

                } catch (IllegalArgumentException e) {

                        resultado.reject(
                                        "tarea.registro.error",
                                        e.getMessage());

                        return "tareas/registro";

                } catch (IllegalStateException e) {

                        resultado.reject(
                                        "tarea.estado.error",
                                        "No se pudo registrar la tarea. "
                                                        + "Verifica la configuracion de los estados.");

                        return "tareas/registro";
                }

                // Mensaje de confirmacion
                redirectAttributes.addFlashAttribute(
                                "exito",
                                "Tarea registrada correctamente.");

                // Datos para ofrecer la asignacion inmediata
                redirectAttributes.addFlashAttribute(
                                "idTareaRegistrada",
                                tareaRegistrada.getIdTarea());

                redirectAttributes.addFlashAttribute(
                                "tituloTareaRegistrada",
                                tareaRegistrada.getTitulo());

                return "redirect:/tareas/nueva";
        }

        // ==========================================
        // HU-05: MOSTRAR FORMULARIO DE ASIGNACION
        // ==========================================

        @GetMapping("/asignar")
        public String mostrarFormularioAsignacion(
                        @RequestParam(name = "idTarea", required = false) Long idTarea,
                        Model model) {

                // Preparar el formulario
                AsignacionTareaForm formulario = new AsignacionTareaForm();

                model.addAttribute(
                                "asignacionTareaForm",
                                formulario);

                // Cargar tareas, colaboradores y prioridades
                List<Tarea> tareasDisponibles = cargarOpcionesAsignacion(model);

                // Verificar si se recibio una tarea preseleccionada
                if (idTarea != null) {

                        Tarea tareaSeleccionada = tareasDisponibles
                                        .stream()
                                        .filter(tarea -> idTarea.equals(tarea.getIdTarea()))
                                        .findFirst()
                                        .orElse(null);

                        if (tareaSeleccionada != null) {

                                // Preseleccionar la tarea en el formulario
                                formulario.setIdTarea(
                                                tareaSeleccionada.getIdTarea());

                                // Enviar sus datos a la vista
                                model.addAttribute(
                                                "tareaPreseleccionada",
                                                tareaSeleccionada);

                        } else {

                                model.addAttribute(
                                                "avisoAsignacion",
                                                "La tarea indicada no esta disponible "
                                                                + "para asignacion.");
                        }
                }

                return "tareas/asignacion";
        }

        // ==========================================
        // HU-05: PROCESAR ASIGNACION
        // ==========================================

        @PostMapping("/asignar")
        public String asignarTarea(
                        @Valid @ModelAttribute("asignacionTareaForm") AsignacionTareaForm formulario,
                        BindingResult resultado,
                        @RequestParam(name = "tareaFijada", defaultValue = "false") boolean tareaFijada,
                        Model model,
                        Authentication authentication,
                        RedirectAttributes redirectAttributes) {

                // Verificar las validaciones del formulario
                if (resultado.hasErrors()) {

                        return mostrarAsignacionConErrores(
                                        model, formulario, tareaFijada);
                }

                try {

                        tareaService.asignarTarea(
                                        formulario.getIdTarea(),
                                        formulario.getIdResponsable(),
                                        formulario.getIdPrioridad(),
                                        formulario.getFechaLimite(),
                                        authentication.getName());

                } catch (IllegalArgumentException e) {

                        resultado.reject(
                                        "tarea.asignacion.error",
                                        e.getMessage());

                        return mostrarAsignacionConErrores(
                                        model, formulario, tareaFijada);
                }

                redirectAttributes.addFlashAttribute(
                                "exito",
                                "Tarea asignada correctamente.");

                return "redirect:/tareas/asignar";
        }

        // ==========================================
        // HU-05: CONSERVAR DATOS ANTE ERRORES
        // ==========================================

        private String mostrarAsignacionConErrores(
                        Model model,
                        AsignacionTareaForm formulario,
                        boolean tareaFijada) {

                // Recuperar opciones del formulario
                List<Tarea> tareasDisponibles = cargarOpcionesAsignacion(model);

                // Restaurar la tarea preseleccionada
                if (tareaFijada && formulario.getIdTarea() != null) {

                        tareasDisponibles.stream()
                                        .filter(tarea -> formulario.getIdTarea()
                                                        .equals(tarea.getIdTarea()))
                                        .findFirst()
                                        .ifPresent(tarea -> model.addAttribute(
                                                        "tareaPreseleccionada",
                                                        tarea));
                }

                return "tareas/asignacion";
        }

        // ==========================================
        // HU-05: CARGAR OPCIONES DEL FORMULARIO
        // ==========================================

        private List<Tarea> cargarOpcionesAsignacion(Model model) {

                // Consultar tareas disponibles
                List<Tarea> tareasDisponibles = tareaService.listarTareasPendientesAsignacion();

                model.addAttribute(
                                "tareasDisponibles",
                                tareasDisponibles);

                // Consultar colaboradores activos
                model.addAttribute(
                                "colaboradores",
                                tareaService.listarColaboradoresActivos());

                // Consultar prioridades
                model.addAttribute(
                                "prioridades",
                                tareaService.listarPrioridades());

                return tareasDisponibles;
        }

        // ==========================================
        // HU-07: CONSULTAR MIS TAREAS
        // ==========================================

        @GetMapping("/mis-tareas")
        public String mostrarMisTareas(
                        Model model,
                        Authentication authentication) {

                // Obtener las tareas del usuario autenticado
                List<Tarea> tareasAsignadas = tareaService.consultarTareasAsignadas(
                                authentication.getName());

                // Enviar las tareas a la vista
                model.addAttribute(
                                "tareasAsignadas",
                                tareasAsignadas);

                // HU-12: Clasificación de vencimientos
                model.addAttribute(
                                "vencimientos",
                                plazoTareaService.obtenerVencimientos(
                                                tareasAsignadas));

                // Mostrar la pantalla Mis tareas
                return "tareas/mis-tareas";
        }

        // ==========================================
        // HU-06 / HU-11: ADMINISTRAR Y FILTRAR TAREAS
        // ==========================================

        @GetMapping("/administrar")
        public String mostrarAdministrarTareas(
                        @RequestParam(name = "titulo", required = false) String titulo,

                        @RequestParam(name = "idResponsable", required = false) Long idResponsable,

                        @RequestParam(name = "idEstado", required = false) Long idEstado,

                        @RequestParam(name = "idPrioridad", required = false) Long idPrioridad,

                        @RequestParam(name = "fechaDesde", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaDesde,

                        @RequestParam(name = "fechaHasta", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaHasta,

                        @RequestParam(name = "cumplimiento", required = false) String cumplimiento,

                        @RequestParam(name = "pagina", defaultValue = "0") int pagina,

                        Model model) {

                Page<Tarea> paginaTareas;

                try {

                        // Validar límite técnico de paginación
                        if (pagina > Integer.MAX_VALUE / 10) {
                                throw new IllegalArgumentException(
                                                "El número de página no es válido.");
                        }

                        // Consultar tareas según los filtros seleccionados
                        paginaTareas = tareaService.consultarTareasFiltradas(
                                        titulo,
                                        idResponsable,
                                        idEstado,
                                        idPrioridad,
                                        fechaDesde,
                                        fechaHasta,
                                        cumplimiento,
                                        pagina);

                        // Ajustar páginas fuera del rango disponible
                        int ultimaPagina = Math.max(
                                        0, paginaTareas.getTotalPages() - 1);

                        if (pagina > ultimaPagina) {

                                paginaTareas = tareaService.consultarTareasFiltradas(
                                                titulo,
                                                idResponsable,
                                                idEstado,
                                                idPrioridad,
                                                fechaDesde,
                                                fechaHasta,
                                                cumplimiento,
                                                ultimaPagina);
                        }

                } catch (IllegalArgumentException ex) {

                        model.addAttribute("errorFiltros", ex.getMessage());

                        paginaTareas = Page.empty(PageRequest.of(0, 10));
                }

                // Enviar resultados y datos de paginación
                model.addAttribute("tareasRegistradas",
                                paginaTareas.getContent());

                model.addAttribute("paginaTareas", paginaTareas);

                // HU-12: Clasificación de vencimientos
                model.addAttribute(
                                "vencimientos",
                                plazoTareaService.obtenerVencimientos(
                                                paginaTareas.getContent()));

                // Conservar los criterios seleccionados
                model.addAttribute("titulo", titulo);
                model.addAttribute("idResponsable", idResponsable);
                model.addAttribute("idEstado", idEstado);
                model.addAttribute("idPrioridad", idPrioridad);
                model.addAttribute("fechaDesde", fechaDesde);
                model.addAttribute("fechaHasta", fechaHasta);
                model.addAttribute("cumplimiento", cumplimiento);

                // Cargar las opciones de los filtros
                model.addAttribute("colaboradores",
                                tareaService.listarColaboradoresParaFiltro());

                model.addAttribute("estados",
                                tareaService.listarEstadosParaFiltro());

                model.addAttribute("prioridades",
                                tareaService.listarPrioridades());

                return "tareas/administrar";
        }

        // ==========================================
        // HU-08: VER DETALLE DE TAREA
        // ==========================================

        @GetMapping("/{idTarea}/detalle")
        public String mostrarDetalleTarea(
                        @PathVariable Long idTarea,
                        Authentication authentication,
                        Model model) {

                Tarea tarea;

                try {

                        // Consultar el detalle de la tarea
                        // y verificar los permisos del usuario
                        tarea = tareaService.obtenerDetalleTarea(
                                        idTarea,
                                        authentication.getName());

                } catch (NoSuchElementException e) {

                        // La tarea solicitada no existe
                        throw new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "La tarea solicitada no existe.");

                } catch (IllegalArgumentException e) {

                        // Identificador de tarea no valido
                        throw new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "La tarea solicitada no existe.");
                }

                // Enviar la informacion a la vista
                model.addAttribute("tarea", tarea);

                // HU-12: Vencimiento y cumplimiento de la tarea

                String vencimiento = plazoTareaService
                                .clasificarVencimiento(tarea)
                                .name();

                LocalDate fechaFinalizacion = null;

                if ("Completada".equals(tarea.getEstado().getNombre())) {

                        fechaFinalizacion = plazoTareaService
                                        .obtenerFechasFinalizacion(
                                                        List.of(tarea.getIdTarea()))
                                        .get(tarea.getIdTarea());
                }

                String cumplimiento = plazoTareaService
                                .clasificarCumplimiento(tarea, fechaFinalizacion)
                                .name();

                model.addAttribute("vencimiento", vencimiento);
                model.addAttribute("fechaFinalizacion", fechaFinalizacion);
                model.addAttribute("cumplimiento", cumplimiento);

                model.addAttribute(
                                "resumenObservaciones",
                                observacionService.consultar(
                                                idTarea,
                                                authentication.getName()));

                model.addAttribute(
                                "historialActividad",
                                historialConsultaService.consultar(
                                                idTarea,
                                                authentication.getName()));

                model.addAttribute(
                                "esResponsableTarea",
                                tarea.getResponsable() != null
                                                && authentication.getName().equalsIgnoreCase(
                                                                tarea.getResponsable().getCorreo()));

                // ==========================================
                // HU-06: OPCIONES PARA REASIGNAR RESPONSABLE
                // ==========================================

                boolean puedeReasignar = authentication
                                .getAuthorities()
                                .stream()
                                .anyMatch(autoridad -> "ROLE_COORDINADOR".equals(
                                                autoridad.getAuthority()))
                                && tarea.getResponsable() != null
                                && ("Pendiente".equals(
                                                tarea.getEstado().getNombre())
                                                || "En proceso".equals(
                                                                tarea.getEstado().getNombre()));

                if (puedeReasignar) {

                        model.addAttribute(
                                        "colaboradoresReasignacion",
                                        tareaService.listarColaboradoresActivos()
                                                        .stream()
                                                        .filter(colaborador -> !colaborador.getIdUsuario()
                                                                        .equals(tarea.getResponsable()
                                                                                        .getIdUsuario()))
                                                        .toList());
                }

                // Mostrar la pantalla de detalle
                return "tareas/detalle";
        }

        // ==========================================
        // HU-06: CANCELAR TAREA
        // ==========================================

        @PostMapping("/{idTarea}/cancelar")
        public String cancelarTarea(
                        @PathVariable Long idTarea,
                        @RequestParam(name = "motivo", required = false) String motivo,
                        Authentication authentication,
                        RedirectAttributes redirectAttributes) {

                try {
                        tareaService.cancelarTarea(
                                        idTarea,
                                        motivo,
                                        authentication.getName());

                        redirectAttributes.addFlashAttribute(
                                        "exito",
                                        "Tarea cancelada correctamente.");

                } catch (IllegalArgumentException e) {

                        redirectAttributes.addFlashAttribute(
                                        "error",
                                        e.getMessage());
                }

                return "redirect:/tareas/"
                                + idTarea + "/detalle";
        }

        // ==========================================
        // HU-06: REASIGNAR RESPONSABLE
        // ==========================================

        @PostMapping("/{idTarea}/reasignar")
        public String reasignarResponsable(
                        @PathVariable Long idTarea,
                        @RequestParam(name = "idNuevoResponsable", required = false) Long idNuevoResponsable,
                        @RequestParam(name = "motivo", required = false) String motivo,
                        Authentication authentication,
                        RedirectAttributes redirectAttributes) {

                try {

                        tareaService.reasignarTarea(
                                        idTarea,
                                        idNuevoResponsable,
                                        motivo,
                                        authentication.getName());

                        redirectAttributes.addFlashAttribute(
                                        "exito",
                                        "Responsable reasignado correctamente.");

                } catch (IllegalArgumentException e) {

                        redirectAttributes.addFlashAttribute(
                                        "error",
                                        e.getMessage());
                }

                return "redirect:/tareas/"
                                + idTarea + "/detalle";
        }

        // ==========================================
        // HU-06: DESASIGNAR RESPONSABLE
        // ==========================================

        @PostMapping("/{idTarea}/desasignar")
        public String desasignarTarea(
                        @PathVariable Long idTarea,
                        @RequestParam(name = "motivo", required = false) String motivo,
                        Authentication authentication,
                        RedirectAttributes redirectAttributes) {

                try {

                        tareaService.desasignarTarea(
                                        idTarea,
                                        motivo,
                                        authentication.getName());

                        redirectAttributes.addFlashAttribute(
                                        "exito",
                                        "Responsable desasignado correctamente.");

                } catch (IllegalArgumentException e) {

                        redirectAttributes.addFlashAttribute(
                                        "error",
                                        e.getMessage());
                }

                return "redirect:/tareas/"
                                + idTarea + "/detalle";
        }

        // ==========================================
        // HU-06: MOSTRAR FORMULARIO DE EDICION
        // ==========================================

        @GetMapping("/{idTarea}/editar")
        public String mostrarFormularioEdicion(
                        @PathVariable Long idTarea,
                        Authentication authentication,
                        Model model) {

                Tarea tarea = obtenerTareaEditable(
                                idTarea,
                                authentication.getName());

                // Preparar formulario con los datos actuales
                EdicionTareaForm formulario = new EdicionTareaForm();

                formulario.setTitulo(tarea.getTitulo());
                formulario.setDescripcion(tarea.getDescripcion());

                formulario.setIdPrioridad(
                                tarea.getPrioridad() != null
                                                ? tarea.getPrioridad().getIdPrioridad()
                                                : null);

                formulario.setFechaLimite(tarea.getFechaLimite());
                formulario.setAccionResponsable("MANTENER");

                model.addAttribute(
                                "edicionTareaForm",
                                formulario);

                return cargarVistaEdicion(model, tarea);
        }

        // ==========================================
        // HU-06: PROCESAR EDICION DE TAREA
        // ==========================================

        @PostMapping("/{idTarea}/editar")
        public String guardarEdicionTarea(
                        @PathVariable Long idTarea,
                        @Valid @ModelAttribute("edicionTareaForm") EdicionTareaForm formulario,
                        BindingResult resultado,
                        Authentication authentication,
                        Model model,
                        RedirectAttributes redirectAttributes) {

                // Conservar los datos si hay errores de formulario
                if (resultado.hasErrors()) {

                        Tarea tarea = obtenerTareaEditable(
                                        idTarea,
                                        authentication.getName());

                        return cargarVistaEdicion(model, tarea);
                }

                try {

                        tareaService.editarTarea(
                                        idTarea,
                                        formulario,
                                        authentication.getName());

                } catch (IllegalArgumentException e) {

                        resultado.reject(
                                        "tarea.edicion.error",
                                        e.getMessage());

                        Tarea tarea = obtenerTareaEditable(
                                        idTarea,
                                        authentication.getName());

                        return cargarVistaEdicion(model, tarea);
                }

                // Confirmacion al guardar correctamente
                redirectAttributes.addFlashAttribute(
                                "exito",
                                "Tarea actualizada correctamente.");

                return "redirect:/tareas/"
                                + idTarea + "/detalle";
        }

        // ==========================================
        // HU-06: VERIFICAR TAREA EDITABLE
        // ==========================================

        private Tarea obtenerTareaEditable(
                        Long idTarea,
                        String correoUsuario) {

                Tarea tarea;

                try {

                        tarea = tareaService.obtenerDetalleTarea(
                                        idTarea,
                                        correoUsuario);

                } catch (NoSuchElementException
                                | IllegalArgumentException e) {

                        throw new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "La tarea solicitada no existe.");
                }

                String estado = tarea.getEstado().getNombre();

                if (!"Pendiente".equals(estado)
                                && !"En proceso".equals(estado)) {

                        throw new ResponseStatusException(
                                        HttpStatus.CONFLICT,
                                        "El estado actual no permite editar la tarea.");
                }

                return tarea;
        }

        // ==========================================
        // HU-06: PREPARAR DATOS DE LA VISTA
        // ==========================================

        private String cargarVistaEdicion(
                        Model model,
                        Tarea tarea) {

                // Informacion actual de la tarea
                model.addAttribute("tarea", tarea);

                // Opciones de prioridad
                model.addAttribute(
                                "prioridadesEdicion",
                                tareaService.listarPrioridades());

                // Colaboradores activos distintos del actual
                model.addAttribute(
                                "colaboradoresEdicion",
                                tareaService.listarColaboradoresActivos()
                                                .stream()
                                                .filter(colaborador -> tarea.getResponsable() == null
                                                                || !colaborador.getIdUsuario()
                                                                                .equals(tarea.getResponsable()
                                                                                                .getIdUsuario()))
                                                .toList());

                return "tareas/edicion";
        }

        // ==========================================
        // HU-09: ACTUALIZAR ESTADO DE TAREA
        // ==========================================

        @PostMapping("/{idTarea}/iniciar")
        public String iniciarTarea(
                        @PathVariable Long idTarea,
                        Authentication authentication,
                        RedirectAttributes redirectAttributes) {

                try {
                        tareaService.iniciarTarea(idTarea, authentication.getName());
                        redirectAttributes.addFlashAttribute("exito",
                                        "Tarea iniciada correctamente.");
                } catch (NoSuchElementException e) {
                        throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                                        "La tarea solicitada no existe.");
                } catch (IllegalArgumentException e) {
                        redirectAttributes.addFlashAttribute("error", e.getMessage());
                }

                return "redirect:/tareas/" + idTarea + "/detalle";
        }

        @PostMapping("/{idTarea}/enviar-revision")
        public String enviarTareaRevision(
                        @PathVariable Long idTarea,
                        Authentication authentication,
                        RedirectAttributes redirectAttributes) {

                try {
                        tareaService.enviarTareaRevision(idTarea, authentication.getName());
                        redirectAttributes.addFlashAttribute("exito",
                                        "Tarea enviada a revisión correctamente.");
                } catch (NoSuchElementException e) {
                        throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                                        "La tarea solicitada no existe.");
                } catch (IllegalArgumentException e) {
                        redirectAttributes.addFlashAttribute("error", e.getMessage());
                }

                return "redirect:/tareas/" + idTarea + "/detalle";
        }

        @PostMapping("/{idTarea}/aprobar")
        public String aprobarTarea(
                        @PathVariable Long idTarea,
                        Authentication authentication,
                        RedirectAttributes redirectAttributes) {

                try {
                        tareaService.aprobarTarea(idTarea, authentication.getName());
                        redirectAttributes.addFlashAttribute("exito",
                                        "Tarea aprobada correctamente.");
                } catch (NoSuchElementException e) {
                        throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                                        "La tarea solicitada no existe.");
                } catch (IllegalArgumentException e) {
                        redirectAttributes.addFlashAttribute("error", e.getMessage());
                }

                return "redirect:/tareas/" + idTarea + "/detalle";
        }

        @PostMapping("/{idTarea}/devolver")
        public String devolverTarea(
                        @PathVariable Long idTarea,
                        @RequestParam(name = "observacion", required = false) String observacion,
                        Authentication authentication,
                        RedirectAttributes redirectAttributes) {

                try {
                        tareaService.devolverTarea(idTarea, observacion, authentication.getName());
                        redirectAttributes.addFlashAttribute("exito",
                                        "Tarea devuelta para corrección correctamente.");
                } catch (NoSuchElementException e) {
                        throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                                        "La tarea solicitada no existe.");
                } catch (IllegalArgumentException e) {
                        redirectAttributes.addFlashAttribute("error", e.getMessage());
                }

                return "redirect:/tareas/" + idTarea + "/detalle";
        }

        // ==========================================
        // HU-10: REGISTRAR OBSERVACIONES
        // ==========================================

        @PostMapping("/{idTarea}/observaciones")
        public String registrarObservacion(
                        @PathVariable Long idTarea,
                        @RequestParam(name = "contenido", required = false) String contenido,
                        Authentication authentication,
                        RedirectAttributes redirectAttributes) {

                try {
                        observacionService.registrar(
                                        idTarea,
                                        contenido,
                                        authentication.getName());

                        redirectAttributes.addFlashAttribute(
                                        "exito",
                                        "Observación registrada correctamente.");

                } catch (NoSuchElementException e) {

                        throw new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "La tarea solicitada no existe.");

                } catch (IllegalArgumentException e) {

                        redirectAttributes.addFlashAttribute(
                                        "error",
                                        e.getMessage());
                }

                redirectAttributes.addFlashAttribute(
                                "abrirObservaciones", true);

                return "redirect:/tareas/" + idTarea + "/detalle";
        }

}
