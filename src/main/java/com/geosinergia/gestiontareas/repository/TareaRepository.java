package com.geosinergia.gestiontareas.repository;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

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
        // BLOQUEO PARA OPERACIONES DE ESCRITURA
        // ==========================================

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("SELECT t FROM Tarea t WHERE t.idTarea = :idTarea")
        Optional<Tarea> findByIdTareaParaActualizar(
                @Param("idTarea") Long idTarea);
}
