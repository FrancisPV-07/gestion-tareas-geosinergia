package com.geosinergia.gestiontareas.service;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.geosinergia.gestiontareas.entity.Observacion;
import com.geosinergia.gestiontareas.entity.Tarea;
import com.geosinergia.gestiontareas.entity.Usuario;
import com.geosinergia.gestiontareas.entity.TipoObservacion;

import com.geosinergia.gestiontareas.repository.ObservacionRepository;
import com.geosinergia.gestiontareas.repository.TareaRepository;
import com.geosinergia.gestiontareas.repository.UsuarioRepository;

@Service
public class ObservacionService {

    private static final Set<String> ESTADOS_REGISTRABLES =
            Set.of("Pendiente", "En proceso", "En revisión");
    private static final DateTimeFormatter FECHA_HORA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private final TareaService tareaService;
    private final TareaRepository tareaRepository;
    private final UsuarioRepository usuarioRepository;
    private final ObservacionRepository observacionRepository;

    public ObservacionService(TareaService tareaService,
            TareaRepository tareaRepository, UsuarioRepository usuarioRepository,
            ObservacionRepository observacionRepository) {
        this.tareaService = tareaService;
        this.tareaRepository = tareaRepository;
        this.usuarioRepository = usuarioRepository;
        this.observacionRepository = observacionRepository;
    }

    @Transactional(readOnly = true)
    public Resumen consultar(Long idTarea, String correoUsuario) {
        // Aplicar los permisos existentes del detalle antes de consultar datos.
        Tarea tarea = tareaService.obtenerDetalleTarea(idTarea, correoUsuario);
        List<Entrada> observaciones = observacionRepository
                .findByTarea_IdTareaOrderByFechaRegistroDescIdObservacionDesc(idTarea)
                .stream().map(ObservacionService::convertir).toList();
        return new Resumen(permiteRegistro(tarea), observaciones);
    }

    @Transactional
    public void registrar(Long idTarea, String contenido, String correoUsuario) {
        if (idTarea == null || idTarea <= 0) {
            throw new IllegalArgumentException("El identificador de la tarea no es válido.");
        }
        if (correoUsuario == null || correoUsuario.isBlank()) {
            throw new AccessDeniedException("No se pudo identificar al usuario autenticado.");
        }
        Usuario actor = usuarioRepository.findByCorreo(correoUsuario)
                .orElseThrow(() -> new AccessDeniedException("El usuario autenticado no existe."));
        String rol = actor.getRol() == null ? "" : actor.getRol().getNombre();
        if (!Boolean.TRUE.equals(actor.getActivo())
                || (!"COORDINADOR".equals(rol) && !"COLABORADOR".equals(rol))) {
            throw new AccessDeniedException("No tiene permisos para registrar observaciones.");
        }

        // Serializar con las operaciones de estado y asignación de la misma tarea.
        Tarea tarea = tareaRepository.findByIdTareaParaActualizar(idTarea)
                .orElseThrow(() -> new NoSuchElementException("La tarea solicitada no existe."));
        if ("COLABORADOR".equals(rol)
                && (tarea.getResponsable() == null
                || !Objects.equals(actor.getIdUsuario(), tarea.getResponsable().getIdUsuario()))) {
            throw new AccessDeniedException("No tiene permisos para registrar observaciones en esta tarea.");
        }
        if (!permiteRegistro(tarea)) {
            throw new IllegalArgumentException("El estado actual no permite registrar observaciones.");
        }
        if (contenido == null || contenido.isBlank()) {
            throw new IllegalArgumentException("La observación es obligatoria.");
        }
        String texto = contenido.strip();
        if (texto.length() > 500) {
            throw new IllegalArgumentException("La observación no puede superar los 500 caracteres.");
        }

        // El autor procede de la sesión y la fecha se genera mediante @PrePersist.
        Observacion observacion = new Observacion();
        observacion.setTarea(tarea);
        observacion.setUsuario(actor);
        observacion.setContenido(texto);
        observacion.setTipoObservacion(TipoObservacion.GENERAL);
        observacionRepository.save(observacion);
        // No modificar estado ni generar evento administrativo.
    }

    private static boolean permiteRegistro(Tarea tarea) {
        return tarea.getEstado() != null
                && Boolean.FALSE.equals(
                        tarea.getEstado().getEsFinal())
                && ESTADOS_REGISTRABLES.contains(
                        tarea.getEstado().getNombre());
    }

    private static Entrada convertir(Observacion observacion) {
        Usuario autor = observacion.getUsuario();
        String rol = autor.getRol().getNombre();
        String rolVisible = switch (rol) {
            case "COORDINADOR" -> "Coordinador";
            case "COLABORADOR" -> "Colaborador";
            default -> rol;
        };
        return new Entrada(observacion.getIdObservacion(),
                autor.getNombres() + " " + autor.getApellidos(),
                inicial(autor.getNombres()) + inicial(autor.getApellidos()),
                rolVisible,
                observacion.getFechaRegistro().format(FECHA_HORA),
                observacion.getContenido(),
                observacion.getTipoObservacion().name());
    }

    private static String inicial(String texto) {
        if (texto == null || texto.isBlank()) return "";
        String limpio = texto.strip();
        return limpio.substring(0, limpio.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT);
    }

    public record Resumen(boolean puedeRegistrar, List<Entrada> observaciones) {}
    public record Entrada(
            Long id,
            String autor,
            String iniciales,
            String rol,
            String fecha,
            String contenido,
            String tipo) {}
}
