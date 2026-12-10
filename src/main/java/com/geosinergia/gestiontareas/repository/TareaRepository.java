package com.geosinergia.gestiontareas.repository;

import java.util.List;
import java.util.Optional;
import java.time.LocalDate;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.geosinergia.gestiontareas.entity.Tarea;

public interface TareaRepository
                extends JpaRepository<Tarea, Long> {

        // ==========================================
        // HU-05: TAREAS PENDIENTES DE ASIGNACION
        // ==========================================

        @EntityGraph(attributePaths = { "estado", "creador" })
        List<Tarea> findByResponsableIsNullAndEstado_NombreOrderByFechaCreacionDesc(
                        String nombreEstado);

        // ==========================================
        // HU-07: CONSULTAR MIS TAREAS
        // ==========================================

        @EntityGraph(attributePaths = {
                        "estado",
                        "prioridad",
                        "creador"
        })
        List<Tarea> findByResponsable_CorreoOrderByFechaCreacionDesc(
                        String correo);



        // ==========================================
        // HU-08: CONSULTAR DETALLE DE TAREA
        // ==========================================

        @EntityGraph(attributePaths = {
                "estado",
                "prioridad",
                "creador",
                "responsable"
        })
        Optional<Tarea> findByIdTarea(Long idTarea);

        // ==========================================
        // HU-06: ADMINISTRAR TAREAS
        // ==========================================

        @EntityGraph(attributePaths = {
                "estado",
                "prioridad",
                "responsable"
        })
        List<Tarea> findAllByOrderByFechaCreacionDescIdTareaDesc();

        // ==========================================
        // HU-11: CONSULTAR Y FILTRAR TAREAS
        // ==========================================

        @EntityGraph(attributePaths = {
                "estado",
                "prioridad",
                "responsable"
        })
        @Query("""
                SELECT t FROM Tarea t
                LEFT JOIN t.responsable r
                LEFT JOIN t.prioridad p
                WHERE (:titulo IS NULL
                OR LOCATE(LOWER(:titulo), LOWER(t.titulo)) > 0)
                AND (:idResponsable IS NULL
                OR (:idResponsable = 0 AND r.idUsuario IS NULL)
                OR r.idUsuario = :idResponsable)
                AND (:idEstado IS NULL
                OR (:idEstado = 0 AND t.estado.esFinal = false)
                OR t.estado.idEstado = :idEstado)
                AND (:idPrioridad IS NULL
                OR (:idPrioridad = 0 AND p.idPrioridad IS NULL)
                OR p.idPrioridad = :idPrioridad)
                AND (:fechaDesde IS NULL
                OR t.fechaLimite >= :fechaDesde)
                AND (:fechaHasta IS NULL
                OR t.fechaLimite <= :fechaHasta)
                ORDER BY t.fechaCreacion DESC, t.idTarea DESC
                """)
        Page<Tarea> consultarTareasFiltradas(
                @Param("titulo") String titulo,
                @Param("idResponsable") Long idResponsable,
                @Param("idEstado") Long idEstado,
                @Param("idPrioridad") Long idPrioridad,
                @Param("fechaDesde") LocalDate fechaDesde,
                @Param("fechaHasta") LocalDate fechaHasta,
                Pageable pageable);

        // ==========================================
        // BLOQUEO PARA OPERACIONES DE ESCRITURA
        // ==========================================

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("SELECT t FROM Tarea t WHERE t.idTarea = :idTarea")
        Optional<Tarea> findByIdTareaParaActualizar(
                @Param("idTarea") Long idTarea);
}
