
package com.geosinergia.gestiontareas.service;

import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Objects;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.geosinergia.gestiontareas.entity.EstadoTarea;
import com.geosinergia.gestiontareas.entity.Prioridad;
import com.geosinergia.gestiontareas.entity.Tarea;
import com.geosinergia.gestiontareas.entity.Usuario;

import com.geosinergia.gestiontareas.repository.EstadoTareaRepository;
import com.geosinergia.gestiontareas.repository.PrioridadRepository;
import com.geosinergia.gestiontareas.repository.TareaRepository;
import com.geosinergia.gestiontareas.repository.UsuarioRepository;

import com.geosinergia.gestiontareas.dto.EdicionTareaForm;

@Service
public class TareaService {

        private final TareaRepository tareaRepository;
        private final EstadoTareaRepository estadoTareaRepository;
        private final UsuarioRepository usuarioRepository;
        private final PrioridadRepository prioridadRepository;
        private final HistorialTareaService historialTareaService;

        public TareaService(
                        TareaRepository tareaRepository,
                        EstadoTareaRepository estadoTareaRepository,
                        UsuarioRepository usuarioRepository,
                        PrioridadRepository prioridadRepository,
                        HistorialTareaService historialTareaService) {

                this.tareaRepository = tareaRepository;
                this.estadoTareaRepository = estadoTareaRepository;
                this.usuarioRepository = usuarioRepository;
                this.prioridadRepository = prioridadRepository;
                this.historialTareaService = historialTareaService;
        }

        // ==========================================
        // HU-04: REGISTRAR TAREA
        // ==========================================

        @Transactional
        public Tarea registrarTarea(
                        String titulo,
                        String descripcion,
                        String correoCoordinador) {

                // Validar los datos de la tarea
                if (titulo == null || titulo.isBlank()) {
                        throw new IllegalArgumentException(
                                        "El titulo de la tarea es obligatorio.");
                }

                if (titulo.trim().length() > 150) {
                        throw new IllegalArgumentException(
                                        "El titulo no puede superar los 150 caracteres.");
                }

                if (descripcion == null || descripcion.isBlank()) {
                        throw new IllegalArgumentException(
                                        "La descripcion de la tarea es obligatoria.");
                }

                // Identificar al usuario autenticado
                Usuario creador = usuarioRepository
                                .findByCorreo(correoCoordinador)
                                .orElseThrow(() -> new IllegalArgumentException(
                                                "El usuario autenticado no existe."));

                // Verificar que sea un coordinador activo
                if (!Boolean.TRUE.equals(creador.getActivo())
                                || !"COORDINADOR".equals(
                                                creador.getRol().getNombre())) {

                        throw new IllegalArgumentException(
                                        "No tiene permisos para registrar tareas.");
                }

                // Consultar el estado inicial
                EstadoTarea estadoPendiente = estadoTareaRepository
                                .findByNombre("Pendiente")
                                .orElseThrow(() -> new IllegalStateException(
                                                "No se encontro el estado Pendiente."));

                // Construir la nueva tarea
                Tarea tarea = new Tarea();

                tarea.setTitulo(titulo.trim());
                tarea.setDescripcion(descripcion.trim());
                tarea.setCreador(creador);
                tarea.setEstado(estadoPendiente);

                // La asignacion se realizara en HU-05
                tarea.setResponsable(null);
                tarea.setPrioridad(null);
                tarea.setFechaLimite(null);

                // Guardar en MySQL
                return tareaRepository.save(tarea);
        }

        // ==========================================
        // HU-05: CONSULTAR TAREAS SIN ASIGNAR
        // ==========================================

        @Transactional(readOnly = true)
        public List<Tarea> listarTareasPendientesAsignacion() {

                return tareaRepository
                                .findByResponsableIsNullAndEstado_NombreOrderByFechaCreacionDesc(
                                                "Pendiente");
        }

        // ==========================================
        // HU-05: CONSULTAR COLABORADORES ACTIVOS
        // ==========================================

        @Transactional(readOnly = true)
        public List<Usuario> listarColaboradoresActivos() {

                return usuarioRepository
                                .findByRol_NombreOrderByApellidosAsc("COLABORADOR")
                                .stream()
                                .filter(usuario -> Boolean.TRUE.equals(usuario.getActivo()))
                                .toList();
        }

        // ==========================================
        // HU-05: CONSULTAR PRIORIDADES
        // ==========================================

        @Transactional(readOnly = true)
        public List<Prioridad> listarPrioridades() {

                return prioridadRepository.findAll();
        }

        // ==========================================
        // HU-05: ASIGNAR TAREA CON AUDITORIA
        // ==========================================

        @Transactional
        public Tarea asignarTarea(
                Long idTarea,
                Long idResponsable,
                Long idPrioridad,
                LocalDate fechaLimite,
                String correoCoordinador) {

                // 1. Validar datos de asignacion
                if (idTarea == null
                        || idResponsable == null
                        || idPrioridad == null
                        || fechaLimite == null) {

                throw new IllegalArgumentException(
                        "Todos los datos de asignacion son obligatorios.");
                }

                if (fechaLimite.isBefore(LocalDate.now())) {
                throw new IllegalArgumentException(
                        "La fecha limite no puede ser anterior a hoy.");
                }

                // 2. Identificar al coordinador
                if (correoCoordinador == null
                        || correoCoordinador.isBlank()) {

                throw new AccessDeniedException(
                        "No se pudo identificar al usuario.");
                }

                Usuario coordinador = usuarioRepository
                        .findByCorreo(correoCoordinador)
                        .orElseThrow(() -> new AccessDeniedException(
                                "El usuario autenticado no existe."));

                if (!Boolean.TRUE.equals(coordinador.getActivo())
                        || !"COORDINADOR".equals(
                                coordinador.getRol().getNombre())) {

                throw new AccessDeniedException(
                        "No tiene permisos para asignar tareas.");
                }

                // 3. Buscar tarea
                Tarea tarea = tareaRepository
                        .findById(idTarea)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "La tarea seleccionada no existe."));

                // 4. Validar que este disponible
                if (!"Pendiente".equals(
                        tarea.getEstado().getNombre())
                        || tarea.getResponsable() != null) {

                throw new IllegalArgumentException(
                        "La tarea no esta disponible para asignacion.");
                }

                // 5. Buscar colaborador
                Usuario responsable = usuarioRepository
                        .findById(idResponsable)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "El colaborador seleccionado no existe."));

                if (!Boolean.TRUE.equals(responsable.getActivo())
                        || !"COLABORADOR".equals(
                                responsable.getRol().getNombre())) {

                throw new IllegalArgumentException(
                        "Debe seleccionar un colaborador activo.");
                }

                // 6. Buscar prioridad
                Prioridad prioridad = prioridadRepository
                        .findById(idPrioridad)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "La prioridad seleccionada no existe."));

                // ==========================================
                // 7. CAPTURAR VALORES ANTERIORES
                // ANTES DE MODIFICAR LA TAREA
                // ==========================================

                Map<String, Object> valoresAnteriores =
                        new LinkedHashMap<>();

                valoresAnteriores.put(
                        "responsableId",
                        tarea.getResponsable() != null
                                ? tarea.getResponsable().getIdUsuario()
                                : null);

                valoresAnteriores.put(
                        "prioridadId",
                        tarea.getPrioridad() != null
                                ? tarea.getPrioridad().getIdPrioridad()
                                : null);

                valoresAnteriores.put(
                        "fechaLimite",
                        tarea.getFechaLimite() != null
                                ? tarea.getFechaLimite().toString()
                                : null);

                valoresAnteriores.put(
                        "estado",
                        tarea.getEstado().getNombre());

                // ==========================================
                // 8. ACTUALIZAR LA TAREA
                // ==========================================

                tarea.setResponsable(responsable);
                tarea.setPrioridad(prioridad);
                tarea.setFechaLimite(fechaLimite);

                // El estado permanece Pendiente
                Tarea tareaAsignada =
                        tareaRepository.save(tarea);

                // ==========================================
                // 9. CAPTURAR VALORES NUEVOS
                // ==========================================

                Map<String, Object> valoresNuevos =
                        new LinkedHashMap<>();

                valoresNuevos.put(
                        "responsableId",
                        tareaAsignada.getResponsable().getIdUsuario());

                valoresNuevos.put(
                        "prioridadId",
                        tareaAsignada.getPrioridad().getIdPrioridad());

                valoresNuevos.put(
                        "fechaLimite",
                        tareaAsignada.getFechaLimite().toString());

                valoresNuevos.put(
                        "estado",
                        tareaAsignada.getEstado().getNombre());

                // ==========================================
                // 10. REGISTRAR EVENTO ASIGNACION
                // ==========================================

                historialTareaService.registrarEvento(
                        tareaAsignada,
                        coordinador,
                        "ASIGNACION",
                        valoresAnteriores,
                        valoresNuevos,
                        null);

                return tareaAsignada;
        }

        // ==========================================
        // HU-07: CONSULTAR TAREAS ASIGNADAS
        // ==========================================

        @Transactional(readOnly = true)
        public List<Tarea> consultarTareasAsignadas(
                        String correoColaborador) {

                // Verificar el correo del usuario autenticado
                if (correoColaborador == null
                                || correoColaborador.isBlank()) {

                        throw new IllegalArgumentException(
                                        "No se pudo identificar al usuario autenticado.");
                }

                // Buscar al usuario en la base de datos
                Usuario colaborador = usuarioRepository
                                .findByCorreo(correoColaborador)
                                .orElseThrow(() -> new IllegalArgumentException(
                                                "El usuario autenticado no existe."));

                // Verificar que sea un colaborador activo
                if (!Boolean.TRUE.equals(colaborador.getActivo())
                                || !"COLABORADOR".equals(
                                                colaborador.getRol().getNombre())) {

                        throw new IllegalArgumentException(
                                        "No tiene permisos para consultar tareas asignadas.");
                }

                // Consultar únicamente sus tareas
                return tareaRepository
                                .findByResponsable_CorreoOrderByFechaCreacionDesc(
                                                colaborador.getCorreo());
        }



        // ==========================================
        // HU-08: CONSULTAR DETALLE DE TAREA
        // ==========================================

        @Transactional(readOnly = true)
        public Tarea obtenerDetalleTarea(
                Long idTarea,
                String correoUsuario) {

                // Validar identificador y usuario autenticado
                if (idTarea == null || idTarea <= 0) {
                throw new IllegalArgumentException(
                        "El identificador de la tarea no es valido.");
                }

                if (correoUsuario == null || correoUsuario.isBlank()) {
                throw new AccessDeniedException(
                        "No se pudo identificar al usuario autenticado.");
                }

                // Obtener al usuario autenticado
                Usuario usuario = usuarioRepository
                        .findByCorreo(correoUsuario)
                        .orElseThrow(() -> new AccessDeniedException(
                                "El usuario autenticado no existe."));

                if (!Boolean.TRUE.equals(usuario.getActivo())) {
                throw new AccessDeniedException(
                        "El usuario no tiene acceso a esta funcion.");
                }

                // Buscar la tarea
                Tarea tarea = tareaRepository
                        .findByIdTarea(idTarea)
                        .orElseThrow(() -> new NoSuchElementException(
                                "La tarea solicitada no existe."));

                String rol = usuario.getRol().getNombre();

                // El coordinador puede consultar cualquier tarea
                if ("COORDINADOR".equals(rol)) {
                return tarea;
                }

                // El colaborador solo puede consultar sus tareas
                if ("COLABORADOR".equals(rol)
                        && tarea.getResponsable() != null
                        && usuario.getIdUsuario().equals(
                                tarea.getResponsable().getIdUsuario())) {

                return tarea;
                }

                // Denegar cualquier otro acceso
                throw new AccessDeniedException(
                        "No tiene permisos para consultar esta tarea.");
        }


        // ==========================================
        // HU-06: CANCELAR TAREA
        // ==========================================

        @Transactional
        public Tarea cancelarTarea(
                Long idTarea,
                String motivo,
                String correoCoordinador) {

                if (idTarea == null || idTarea <= 0) {
                throw new IllegalArgumentException(
                        "El identificador de la tarea no es valido.");
                }

                if (correoCoordinador == null
                        || correoCoordinador.isBlank()) {
                throw new AccessDeniedException(
                        "No se pudo identificar al usuario.");
                }

                Usuario actor = usuarioRepository
                        .findByCorreo(correoCoordinador)
                        .orElseThrow(() -> new AccessDeniedException(
                                "El usuario autenticado no existe."));

                if (!Boolean.TRUE.equals(actor.getActivo())
                        || !"COORDINADOR".equals(
                                actor.getRol().getNombre())) {
                throw new AccessDeniedException(
                        "No tiene permisos para cancelar tareas.");
                }

                if (motivo == null || motivo.isBlank()) {
                throw new IllegalArgumentException(
                        "El motivo de cancelacion es obligatorio.");
                }

                Tarea tarea = tareaRepository
                        .findByIdTarea(idTarea)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "La tarea seleccionada no existe."));

                String estadoAnterior = tarea.getEstado().getNombre();

                if (!"Pendiente".equals(estadoAnterior)
                        && !"En proceso".equals(estadoAnterior)) {
                throw new IllegalArgumentException(
                        "El estado actual no permite cancelar la tarea.");
                }

                EstadoTarea estadoCancelada = estadoTareaRepository
                        .findByNombre("Cancelada")
                        .orElseThrow(() -> new IllegalStateException(
                                "No existe el estado Cancelada."));

                tarea.setEstado(estadoCancelada);
                tareaRepository.save(tarea);

                historialTareaService.registrarEvento(
                        tarea,
                        actor,
                        "CANCELACION",
                        Map.of("estado", estadoAnterior),
                        Map.of("estado", "Cancelada"),
                        motivo.trim());

                return tarea;
        }

        // ==========================================
        // HU-06: REASIGNAR RESPONSABLE
        // ==========================================

        @Transactional
        public Tarea reasignarTarea(
                Long idTarea,
                Long idNuevoResponsable,
                String motivo,
                String correoCoordinador) {

                // 1. Validar identificadores
                if (idTarea == null || idTarea <= 0
                        || idNuevoResponsable == null
                        || idNuevoResponsable <= 0) {
                throw new IllegalArgumentException(
                        "Los identificadores no son validos.");
                }

                // 2. Identificar al usuario autenticado
                if (correoCoordinador == null
                        || correoCoordinador.isBlank()) {
                throw new AccessDeniedException(
                        "No se pudo identificar al usuario.");
                }

                Usuario coordinador = usuarioRepository
                        .findByCorreo(correoCoordinador)
                        .orElseThrow(() -> new AccessDeniedException(
                                "El usuario autenticado no existe."));

                // 3. Verificar permisos
                if (!Boolean.TRUE.equals(coordinador.getActivo())
                        || !"COORDINADOR".equals(
                                coordinador.getRol().getNombre())) {
                throw new AccessDeniedException(
                        "No tiene permisos para reasignar tareas.");
                }

                // 4. Validar motivo obligatorio
                if (motivo == null || motivo.isBlank()) {
                throw new IllegalArgumentException(
                        "El motivo de reasignacion es obligatorio.");
                }

                // 5. Consultar la tarea
                Tarea tarea = tareaRepository
                        .findByIdTarea(idTarea)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "La tarea seleccionada no existe."));

                String estadoAnterior = tarea.getEstado().getNombre();

                // 6. Validar el estado actual
                if (!"Pendiente".equals(estadoAnterior)
                        && !"En proceso".equals(estadoAnterior)) {
                throw new IllegalArgumentException(
                        "El estado actual no permite reasignar la tarea.");
                }

                // 7. Verificar el responsable actual
                Usuario responsableAnterior = tarea.getResponsable();

                if (responsableAnterior == null) {
                throw new IllegalArgumentException(
                        "La tarea no tiene un responsable para reasignar.");
                }

                // 8. Consultar el nuevo responsable
                Usuario nuevoResponsable = usuarioRepository
                        .findById(idNuevoResponsable)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "El colaborador seleccionado no existe."));

                // 9. Validar colaborador activo
                if (!Boolean.TRUE.equals(nuevoResponsable.getActivo())
                        || !"COLABORADOR".equals(
                                nuevoResponsable.getRol().getNombre())) {
                throw new IllegalArgumentException(
                        "Debe seleccionar un colaborador activo.");
                }

                // 10. Impedir reasignacion al mismo responsable
                if (responsableAnterior.getIdUsuario()
                        .equals(nuevoResponsable.getIdUsuario())) {
                throw new IllegalArgumentException(
                        "Seleccione un colaborador diferente al actual.");
                }

                // 11. Obtener el estado Pendiente
                EstadoTarea estadoPendiente = estadoTareaRepository
                        .findByNombre("Pendiente")
                        .orElseThrow(() -> new IllegalStateException(
                                "No existe el estado Pendiente."));

                // 12. Aplicar reasignacion
                tarea.setResponsable(nuevoResponsable);
                tarea.setEstado(estadoPendiente);

                // Se mantienen prioridad y fecha limite
                tareaRepository.save(tarea);

                // 13. Registrar el evento de auditoria
                historialTareaService.registrarEvento(
                        tarea,
                        coordinador,
                        "REASIGNACION",
                        Map.of(
                                "responsableId",
                                responsableAnterior.getIdUsuario(),
                                "estado",
                                estadoAnterior
                        ),
                        Map.of(
                                "responsableId",
                                nuevoResponsable.getIdUsuario(),
                                "estado",
                                "Pendiente"
                        ),
                        motivo.trim()
                );

                return tarea;
        }

        // ==========================================
        // HU-06: DESASIGNAR RESPONSABLE
        // ==========================================

        @Transactional
        public Tarea desasignarTarea(
                Long idTarea,
                String motivo,
                String correoCoordinador) {

                // 1. Validar identificador
                if (idTarea == null || idTarea <= 0) {
                throw new IllegalArgumentException(
                        "El identificador de la tarea no es valido.");
                }

                // 2. Validar usuario autenticado
                if (correoCoordinador == null
                        || correoCoordinador.isBlank()) {
                throw new AccessDeniedException(
                        "No se pudo identificar al usuario.");
                }

                // 3. Buscar al coordinador
                Usuario coordinador = usuarioRepository
                        .findByCorreo(correoCoordinador)
                        .orElseThrow(() -> new AccessDeniedException(
                                "El usuario autenticado no existe."));

                // 4. Verificar permisos
                if (!Boolean.TRUE.equals(coordinador.getActivo())
                        || !"COORDINADOR".equals(
                                coordinador.getRol().getNombre())) {
                throw new AccessDeniedException(
                        "No tiene permisos para desasignar tareas.");
                }

                // 5. Validar motivo obligatorio
                if (motivo == null || motivo.isBlank()) {
                throw new IllegalArgumentException(
                        "El motivo de desasignacion es obligatorio.");
                }

                // 6. Consultar la tarea
                Tarea tarea = tareaRepository
                        .findByIdTarea(idTarea)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "La tarea seleccionada no existe."));

                String estadoAnterior = tarea.getEstado().getNombre();

                // 7. Validar estado permitido
                if (!"Pendiente".equals(estadoAnterior)
                        && !"En proceso".equals(estadoAnterior)) {
                throw new IllegalArgumentException(
                        "El estado actual no permite desasignar la tarea.");
                }

                // 8. Comprobar que tenga responsable
                if (tarea.getResponsable() == null) {
                throw new IllegalArgumentException(
                        "La tarea ya se encuentra sin responsable.");
                }

                // 9. Guardar valores anteriores
                Map<String, Object> valoresAnteriores =
                        new LinkedHashMap<>();

                valoresAnteriores.put(
                        "responsableId",
                        tarea.getResponsable().getIdUsuario());

                valoresAnteriores.put(
                        "prioridadId",
                        tarea.getPrioridad() != null
                                ? tarea.getPrioridad().getIdPrioridad()
                                : null);

                valoresAnteriores.put(
                        "fechaLimite",
                        tarea.getFechaLimite() != null
                                ? tarea.getFechaLimite().toString()
                                : null);

                valoresAnteriores.put(
                        "estado",
                        estadoAnterior);

                // 10. Obtener estado Pendiente
                EstadoTarea estadoPendiente = estadoTareaRepository
                        .findByNombre("Pendiente")
                        .orElseThrow(() -> new IllegalStateException(
                                "No existe el estado Pendiente."));

                // 11. Quitar datos de asignacion
                tarea.setResponsable(null);
                tarea.setPrioridad(null);
                tarea.setFechaLimite(null);
                tarea.setEstado(estadoPendiente);

                // 12. Guardar tarea
                tareaRepository.save(tarea);

                // 13. Preparar valores nuevos del historial
                Map<String, Object> valoresNuevos =
                        new LinkedHashMap<>();

                valoresNuevos.put("responsableId", null);
                valoresNuevos.put("prioridadId", null);
                valoresNuevos.put("fechaLimite", null);
                valoresNuevos.put("estado", "Pendiente");

                // 14. Registrar evento de auditoria
                historialTareaService.registrarEvento(
                        tarea,
                        coordinador,
                        "DESASIGNACION",
                        valoresAnteriores,
                        valoresNuevos,
                        motivo.trim());

                return tarea;
        }

        // ==========================================
        // HU-06: EDITAR TAREA
        // ==========================================

        @Transactional
        public Tarea editarTarea(
                Long idTarea,
                EdicionTareaForm formulario,
                String correoCoordinador) {

                // 1. Validar datos basicos
                if (idTarea == null || idTarea <= 0) {
                throw new IllegalArgumentException(
                        "El identificador de la tarea no es valido.");
                }

                if (formulario == null) {
                throw new IllegalArgumentException(
                        "Los datos de edicion son obligatorios.");
                }

                String titulo = formulario.getTitulo() == null
                        ? "" : formulario.getTitulo().trim();

                String descripcion = formulario.getDescripcion() == null
                        ? "" : formulario.getDescripcion().trim();

                if (titulo.isEmpty() || titulo.length() > 150) {
                throw new IllegalArgumentException(
                        "El titulo es obligatorio y no puede superar "
                        + "los 150 caracteres.");
                }

                if (descripcion.isEmpty()) {
                throw new IllegalArgumentException(
                        "La descripcion de la tarea es obligatoria.");
                }

                // 2. Validar coordinador autenticado
                if (correoCoordinador == null
                        || correoCoordinador.isBlank()) {
                throw new AccessDeniedException(
                        "No se pudo identificar al usuario.");
                }

                Usuario coordinador = usuarioRepository
                        .findByCorreo(correoCoordinador)
                        .orElseThrow(() -> new AccessDeniedException(
                                "El usuario autenticado no existe."));

                if (!Boolean.TRUE.equals(coordinador.getActivo())
                        || !"COORDINADOR".equals(
                                coordinador.getRol().getNombre())) {
                throw new AccessDeniedException(
                        "No tiene permisos para editar tareas.");
                }

                // 3. Buscar tarea y validar estado
                Tarea tarea = tareaRepository
                        .findByIdTarea(idTarea)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "La tarea seleccionada no existe."));

                String estadoAnterior = tarea.getEstado().getNombre();

                if (!"Pendiente".equals(estadoAnterior)
                        && !"En proceso".equals(estadoAnterior)) {
                throw new IllegalArgumentException(
                        "El estado actual no permite editar la tarea.");
                }

                // 4. Validar accion sobre responsable
                String accion = formulario.getAccionResponsable();

                if (accion == null || accion.isBlank()) {
                accion = "MANTENER";
                } else {
                accion = accion.trim();
                }

                if (!"MANTENER".equals(accion)
                        && !"REASIGNAR".equals(accion)
                        && !"DESASIGNAR".equals(accion)) {
                throw new IllegalArgumentException(
                        "La accion sobre el responsable no es valida.");
                }

                String motivo = formulario.getMotivoResponsable();

                if (!"MANTENER".equals(accion)) {
                if (motivo == null || motivo.isBlank()) {
                        throw new IllegalArgumentException(
                                "Debe indicar el motivo de la operacion.");
                }

                motivo = motivo.trim();

                if (motivo.length() > 500) {
                        throw new IllegalArgumentException(
                                "El motivo no puede superar los 500 caracteres.");
                }
                }

                // 5. Conservar los valores originales
                String tituloAnterior = tarea.getTitulo();
                String descripcionAnterior = tarea.getDescripcion();

                Usuario responsableAnterior = tarea.getResponsable();

                Long idResponsableAnterior =
                        responsableAnterior != null
                                ? responsableAnterior.getIdUsuario()
                                : null;

                Long idPrioridadAnterior =
                        tarea.getPrioridad() != null
                                ? tarea.getPrioridad().getIdPrioridad()
                                : null;

                LocalDate fechaAnterior = tarea.getFechaLimite();

                // 6. Determinar responsable nuevo
                Usuario responsableNuevo = responsableAnterior;

                if ("REASIGNAR".equals(accion)) {

                if (responsableAnterior == null) {
                        throw new IllegalArgumentException(
                                "La tarea no tiene responsable para reasignar.");
                }

                Long idNuevo = formulario.getIdNuevoResponsable();

                if (idNuevo == null || idNuevo <= 0) {
                        throw new IllegalArgumentException(
                                "Debe seleccionar un nuevo responsable.");
                }

                if (idNuevo.equals(idResponsableAnterior)) {
                        throw new IllegalArgumentException(
                                "Seleccione un colaborador diferente al actual.");
                }

                responsableNuevo = usuarioRepository
                        .findById(idNuevo)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "El colaborador seleccionado no existe."));

                if (!Boolean.TRUE.equals(responsableNuevo.getActivo())
                        || !"COLABORADOR".equals(
                                responsableNuevo.getRol().getNombre())) {
                        throw new IllegalArgumentException(
                                "Debe seleccionar un colaborador activo.");
                }
                }

                if ("DESASIGNAR".equals(accion)) {

                if (responsableAnterior == null) {
                        throw new IllegalArgumentException(
                                "La tarea ya se encuentra sin responsable.");
                }

                responsableNuevo = null;
                }

                // 7. Validar prioridad y fecha limite
                Prioridad prioridadNueva = null;
                LocalDate fechaNueva = null;

                if (responsableNuevo != null) {

                if (formulario.getIdPrioridad() == null
                        || formulario.getFechaLimite() == null) {
                        throw new IllegalArgumentException(
                                "La prioridad y fecha limite son obligatorias "
                                + "para tareas asignadas.");
                }

                prioridadNueva = prioridadRepository
                        .findById(formulario.getIdPrioridad())
                        .orElseThrow(() -> new IllegalArgumentException(
                                "La prioridad seleccionada no existe."));

                fechaNueva = formulario.getFechaLimite();

                // Permitir conservar un plazo vencido existente,
                // pero impedir establecer una nueva fecha pasada
                if (!Objects.equals(fechaAnterior, fechaNueva)
                        && fechaNueva.isBefore(LocalDate.now())) {
                        throw new IllegalArgumentException(
                                "La nueva fecha limite no puede ser anterior a hoy.");
                }

                } else if ("MANTENER".equals(accion)
                        && (formulario.getIdPrioridad() != null
                        || formulario.getFechaLimite() != null)) {

                throw new IllegalArgumentException(
                        "Una tarea sin responsable debe asignarse "
                        + "desde Asignar pendientes.");
                }

                // 8. Determinar el estado resultante
                EstadoTarea estadoNuevo = tarea.getEstado();

                if (!"MANTENER".equals(accion)) {
                estadoNuevo = estadoTareaRepository
                        .findByNombre("Pendiente")
                        .orElseThrow(() -> new IllegalStateException(
                                "No existe el estado Pendiente."));
                }

                Long idPrioridadNueva =
                        prioridadNueva != null
                                ? prioridadNueva.getIdPrioridad()
                                : null;

                // 9. Preparar auditoria de EDICION
                Map<String, Object> anteriorEdicion =
                        new LinkedHashMap<>();

                Map<String, Object> nuevoEdicion =
                        new LinkedHashMap<>();

                if (!Objects.equals(tituloAnterior, titulo)) {
                anteriorEdicion.put("titulo", tituloAnterior);
                nuevoEdicion.put("titulo", titulo);
                }

                if (!Objects.equals(descripcionAnterior, descripcion)) {
                anteriorEdicion.put("descripcion", descripcionAnterior);
                nuevoEdicion.put("descripcion", descripcion);
                }

                // Los cambios de prioridad y plazo se registran en
                // EDICION solo cuando se mantiene el responsable.
                if ("MANTENER".equals(accion)) {

                if (!Objects.equals(
                        idPrioridadAnterior, idPrioridadNueva)) {
                        anteriorEdicion.put(
                                "prioridadId", idPrioridadAnterior);
                        nuevoEdicion.put(
                                "prioridadId", idPrioridadNueva);
                }

                if (!Objects.equals(fechaAnterior, fechaNueva)) {
                        anteriorEdicion.put(
                                "fechaLimite",
                                fechaAnterior != null
                                        ? fechaAnterior.toString() : null);

                        nuevoEdicion.put(
                                "fechaLimite",
                                fechaNueva != null
                                        ? fechaNueva.toString() : null);
                }
                }

                if ("MANTENER".equals(accion)
                        && anteriorEdicion.isEmpty()) {
                throw new IllegalArgumentException(
                        "No se detectaron cambios para guardar.");
                }

                // 10. Aplicar modificaciones
                tarea.setTitulo(titulo);
                tarea.setDescripcion(descripcion);
                tarea.setResponsable(responsableNuevo);
                tarea.setPrioridad(prioridadNueva);
                tarea.setFechaLimite(fechaNueva);
                tarea.setEstado(estadoNuevo);

                // No modificar creador ni fecha de creacion
                Tarea tareaEditada = tareaRepository.save(tarea);

                // 11. Auditar cambio de responsable, si existe
                if (!"MANTENER".equals(accion)) {

                Map<String, Object> anteriorResponsable =
                        new LinkedHashMap<>();

                anteriorResponsable.put(
                        "responsableId", idResponsableAnterior);
                anteriorResponsable.put(
                        "prioridadId", idPrioridadAnterior);
                anteriorResponsable.put(
                        "fechaLimite",
                        fechaAnterior != null
                                ? fechaAnterior.toString() : null);
                anteriorResponsable.put(
                        "estado", estadoAnterior);

                Map<String, Object> nuevoResponsable =
                        new LinkedHashMap<>();

                nuevoResponsable.put(
                        "responsableId",
                        responsableNuevo != null
                                ? responsableNuevo.getIdUsuario() : null);
                nuevoResponsable.put(
                        "prioridadId", idPrioridadNueva);
                nuevoResponsable.put(
                        "fechaLimite",
                        fechaNueva != null
                                ? fechaNueva.toString() : null);
                nuevoResponsable.put("estado", "Pendiente");

                String tipoEvento = "REASIGNAR".equals(accion)
                        ? "REASIGNACION" : "DESASIGNACION";

                historialTareaService.registrarEvento(
                        tareaEditada,
                        coordinador,
                        tipoEvento,
                        anteriorResponsable,
                        nuevoResponsable,
                        motivo);
                }

                // 12. Auditar los cambios generales
                if (!anteriorEdicion.isEmpty()) {

                historialTareaService.registrarEvento(
                        tareaEditada,
                        coordinador,
                        "EDICION",
                        anteriorEdicion,
                        nuevoEdicion,
                        null);
                }

                return tareaEditada;
        }

        // ==========================================
        // HU-06: LISTAR TAREAS REGISTRADAS
        // ==========================================

        @Transactional(readOnly = true)
        public List<Tarea> listarTareasRegistradas() {

        return tareaRepository
                .findAllByOrderByFechaCreacionDescIdTareaDesc();
        }

}
