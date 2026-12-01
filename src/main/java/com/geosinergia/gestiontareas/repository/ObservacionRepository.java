package com.geosinergia.gestiontareas.repository;

import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import com.geosinergia.gestiontareas.entity.Observacion;

public interface ObservacionRepository extends JpaRepository<Observacion, Long> {
    @EntityGraph(attributePaths = {"usuario", "usuario.rol"})
    List<Observacion> findByTarea_IdTareaOrderByFechaRegistroDescIdObservacionDesc(Long idTarea);
}
