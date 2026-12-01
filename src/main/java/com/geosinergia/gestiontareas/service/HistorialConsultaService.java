package com.geosinergia.gestiontareas.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.geosinergia.gestiontareas.entity.HistorialTarea;
import com.geosinergia.gestiontareas.repository.HistorialTareaRepository;
import com.geosinergia.gestiontareas.repository.PrioridadRepository;
import com.geosinergia.gestiontareas.repository.UsuarioRepository;

@Service
public class HistorialConsultaService {
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    private static final List<String> CAMPOS = List.of("titulo", "descripcion", "responsableId", "prioridadId", "fechaLimite", "estado");
    private final TareaService tareaService;
    private final HistorialTareaRepository historialRepository;
    private final UsuarioRepository usuarioRepository;
    private final PrioridadRepository prioridadRepository;

    public HistorialConsultaService(TareaService tareaService, HistorialTareaRepository historialRepository,
            UsuarioRepository usuarioRepository, PrioridadRepository prioridadRepository) {
        this.tareaService = tareaService;
        this.historialRepository = historialRepository;
        this.usuarioRepository = usuarioRepository;
        this.prioridadRepository = prioridadRepository;
    }

    @Transactional(readOnly = true)
    public List<Evento> consultar(Long idTarea, String correoUsuario) {
        // Reutilizar exactamente la autorización de detalle; no exponer tareas ajenas.
        tareaService.obtenerDetalleTarea(idTarea, correoUsuario);
        var historial = historialRepository.findByTarea_IdTareaOrderByFechaEventoDescIdHistorialDesc(idTarea);
        Set<Long> responsables = new HashSet<>();
        Set<Long> prioridades = new HashSet<>();
        for (HistorialTarea h : historial) {
            recogerIds(h.getValorAnterior(), responsables, prioridades);
            recogerIds(h.getValorNuevo(), responsables, prioridades);
        }
        Map<Long, String> nombres = new HashMap<>();
        usuarioRepository.findAllById(responsables).forEach(u -> nombres.put(u.getIdUsuario(), u.getNombres() + " " + u.getApellidos()));
        Map<Long, String> etiquetas = new HashMap<>();
        prioridadRepository.findAllById(prioridades).forEach(p -> etiquetas.put(p.getIdPrioridad(), p.getNombre()));
        return historial.stream().map(h -> convertir(h, nombres, etiquetas)).toList();
    }

    private static void recogerIds(Map<String, Object> datos, Set<Long> responsables, Set<Long> prioridades) {
        if (datos == null) return;
        if (datos.get("responsableId") instanceof Number n) responsables.add(n.longValue());
        if (datos.get("prioridadId") instanceof Number n) prioridades.add(n.longValue());
    }

    private static Evento convertir(HistorialTarea h, Map<Long, String> nombres, Map<Long, String> prioridades) {
        Map<String, Object> anterior = h.getValorAnterior() == null ? Map.of() : h.getValorAnterior();
        Map<String, Object> nuevo = h.getValorNuevo() == null ? Map.of() : h.getValorNuevo();
        boolean creacion = "CREACION".equals(h.getTipoEvento());
        Set<String> campos = new LinkedHashSet<>(CAMPOS);
        campos.addAll(anterior.keySet());
        campos.addAll(nuevo.keySet());
        List<Cambio> cambios = new ArrayList<>();
        for (String campo : campos) {
            if (!anterior.containsKey(campo) && !nuevo.containsKey(campo)) continue;
            Object a = anterior.get(campo), b = nuevo.get(campo);
            if (!creacion && Objects.equals(a, b)) continue;
            cambios.add(new Cambio(etiqueta(campo), valor(campo, a, nombres, prioridades),
                    valor(campo, b, nombres, prioridades), claseEstado(campo, a), claseEstado(campo, b), !creacion));
        }
        return new Evento(h.getIdHistorial(), h.getFechaEvento().format(FECHA_HORA),
                h.getUsuarioActor().getNombres() + " " + h.getUsuarioActor().getApellidos(),
                accion(h.getTipoEvento(), anterior.get("estado"), nuevo.get("estado")), h.getMotivo(), List.copyOf(cambios));
    }

    private static String accion(String tipo, Object anterior, Object nuevo) {
        return switch (tipo) {
            case "CREACION" -> "Creación de tarea";
            case "ASIGNACION" -> "Asignación de responsable";
            case "EDICION" -> "Edición de tarea";
            case "REASIGNACION" -> "Reasignación de responsable";
            case "DESASIGNACION" -> "Desasignación de responsable";
            case "CANCELACION" -> "Cancelación de tarea";
            case "CAMBIO_ESTADO" -> {
                if ("Pendiente".equals(anterior) && "En proceso".equals(nuevo)) yield "Inicio de tarea";
                if ("En proceso".equals(anterior) && "En revisión".equals(nuevo)) yield "Envío a revisión";
                if ("En revisión".equals(anterior) && "En proceso".equals(nuevo)) yield "Devolución para corrección";
                if ("En revisión".equals(anterior) && "Completada".equals(nuevo)) yield "Tarea aprobada";
                yield "Cambio de estado";
            }
            default -> tipo;
        };
    }

    private static String etiqueta(String campo) {
        return switch (campo) {
            case "titulo" -> "Título";
            case "descripcion" -> "Descripción";
            case "responsableId" -> "Responsable";
            case "prioridadId" -> "Prioridad";
            case "fechaLimite" -> "Fecha límite";
            case "estado" -> "Estado";
            default -> campo;
        };
    }

    private static String valor(String campo, Object dato, Map<Long, String> nombres, Map<Long, String> prioridades) {
        if (dato == null) return switch (campo) {
            case "responsableId" -> "Sin asignar";
            case "prioridadId" -> "Sin prioridad";
            case "fechaLimite" -> "Sin fecha";
            default -> "—";
        };
        if (dato instanceof Number n) {
            if ("responsableId".equals(campo)) return nombres.getOrDefault(n.longValue(), "Usuario #" + n.longValue());
            if ("prioridadId".equals(campo)) return prioridades.getOrDefault(n.longValue(), "Prioridad #" + n.longValue());
        }
        if ("fechaLimite".equals(campo)) {
            try { return LocalDate.parse(dato.toString()).format(FECHA); }
            catch (java.time.format.DateTimeParseException e) { return dato.toString(); }
        }
        return dato.toString();
    }

    private static String claseEstado(String campo, Object dato) {
        if (!"estado".equals(campo) || dato == null) return "";
        return switch (dato.toString()) {
            case "Pendiente" -> "mis-tareas-estado estado-pendiente";
            case "En proceso" -> "mis-tareas-estado estado-proceso";
            case "En revisión" -> "mis-tareas-estado estado-revision";
            case "Completada" -> "mis-tareas-estado estado-completada";
            case "Cancelada" -> "mis-tareas-estado estado-cancelada";
            default -> "";
        };
    }

    public record Evento(Long id, String fecha, String actor, String accion, String motivo, List<Cambio> cambios) {}
    public record Cambio(String campo, String anterior, String nuevo, String claseAnterior, String claseNueva, boolean mostrarAnterior) {}
}
