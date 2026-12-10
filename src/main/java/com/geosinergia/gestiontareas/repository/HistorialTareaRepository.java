package com.geosinergia.gestiontareas.repository;

import java.util.List;
import java.util.Collection;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.geosinergia.gestiontareas.entity.HistorialTarea;

public interface HistorialTareaRepository
        extends JpaRepository<HistorialTarea, Long> {

    @EntityGraph(attributePaths = { "usuarioActor" })
    List<HistorialTarea> findByTarea_IdTareaOrderByFechaEventoDescIdHistorialDesc(
            Long idTarea);

    // HU-12: Consultar eventos para determinar la finalización
    List<HistorialTarea> findByTarea_IdTareaInAndTipoEventoOrderByFechaEventoDescIdHistorialDesc(
            Collection<Long> idsTarea,
            String tipoEvento);
}
