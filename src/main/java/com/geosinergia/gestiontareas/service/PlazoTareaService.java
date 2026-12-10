package com.geosinergia.gestiontareas.service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.geosinergia.gestiontareas.entity.Tarea;
import com.geosinergia.gestiontareas.entity.HistorialTarea;
import com.geosinergia.gestiontareas.repository.HistorialTareaRepository;

@Service
public class PlazoTareaService {

    private final HistorialTareaRepository historialRepository;

    public PlazoTareaService(
            HistorialTareaRepository historialRepository) {

        this.historialRepository = historialRepository;
    }

    private static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");

    public static final int DIAS_PROXIMOS_VENCIMIENTO = 3;

    public enum Vencimiento {

        VENCIDA,
        PROXIMA_A_VENCER,
        SIN_ALERTA

    }

    public enum Cumplimiento {

        A_TIEMPO,
        FUERA_DE_PLAZO,
        NO_APLICA,
        NO_EVALUABLE

    }

    public LocalDate obtenerFechaActual() {

        return LocalDate.now(ZONA_LIMA);
    }

    public Vencimiento clasificarVencimiento(Tarea tarea) {

        return clasificarVencimiento(
                tarea, obtenerFechaActual());
    }

    public Vencimiento clasificarVencimiento(
            Tarea tarea, LocalDate hoy) {

        // Excluir tareas sin fecha límite o estado.

        if (tarea == null
                || tarea.getFechaLimite() == null
                || tarea.getEstado() == null) {

            return Vencimiento.SIN_ALERTA;
        }

        // Excluir tareas en estados finales.

        if (Boolean.TRUE.equals(
                tarea.getEstado().getEsFinal())) {

            return Vencimiento.SIN_ALERTA;
        }

        LocalDate fechaLimite = tarea.getFechaLimite();

        // Tarea vencida.

        if (fechaLimite.isBefore(hoy)) {

            return Vencimiento.VENCIDA;
        }

        // Tarea próxima a vencer.

        if (!fechaLimite.isAfter(
                hoy.plusDays(DIAS_PROXIMOS_VENCIMIENTO))) {

            return Vencimiento.PROXIMA_A_VENCER;
        }

        return Vencimiento.SIN_ALERTA;
    }

    // HU-12: Obtener fechas de finalización desde el historial

    @Transactional(readOnly = true)
    public Map<Long, LocalDate> obtenerFechasFinalizacion(
            Collection<Long> idsTarea) {

        Map<Long, LocalDate> fechas = new HashMap<>();

        if (idsTarea == null || idsTarea.isEmpty()) {

            return fechas;
        }

        var eventos = historialRepository
                .findByTarea_IdTareaInAndTipoEventoOrderByFechaEventoDescIdHistorialDesc(
                        idsTarea,
                        "CAMBIO_ESTADO");

        for (HistorialTarea evento : eventos) {

            if (evento.getValorNuevo() != null
                    && "Completada".equals(
                            evento.getValorNuevo().get("estado"))
                    && evento.getFechaEvento() != null) {

                fechas.putIfAbsent(
                        evento.getTarea().getIdTarea(),
                        evento.getFechaEvento().toLocalDate());
            }
        }

        return fechas;
    }

    // HU-12: Clasificar el cumplimiento del plazo

    public Cumplimiento clasificarCumplimiento(
            Tarea tarea,
            LocalDate fechaFinalizacion) {

        if (tarea == null
                || tarea.getEstado() == null
                || tarea.getFechaLimite() == null
                || !"Completada".equals(
                        tarea.getEstado().getNombre())) {

            return Cumplimiento.NO_APLICA;
        }

        // No existe evidencia histórica de finalización.

        if (fechaFinalizacion == null) {

            return Cumplimiento.NO_EVALUABLE;
        }

        // Finalización posterior a la fecha límite.

        if (fechaFinalizacion.isAfter(
                tarea.getFechaLimite())) {

            return Cumplimiento.FUERA_DE_PLAZO;
        }

        return Cumplimiento.A_TIEMPO;
    }

    // HU-12: Clasificar vencimientos de un conjunto de tareas

    public Map<Long, String> obtenerVencimientos(
            Collection<Tarea> tareas) {

        Map<Long, String> vencimientos = new HashMap<>();

        LocalDate hoy = obtenerFechaActual();

        for (Tarea tarea : tareas) {

            Vencimiento vencimiento = clasificarVencimiento(tarea, hoy);

            vencimientos.put(
                    tarea.getIdTarea(),
                    vencimiento.name());
        }

        return vencimientos;
    }

    // HU-11 / HU-12: Filtrar tareas por cumplimiento

    public List<Tarea> filtrarPorCumplimiento(
            List<Tarea> tareas,
            String criterio) {

        LocalDate hoy = obtenerFechaActual();

        if ("VENCIDA".equals(criterio)
                || "PROXIMA_A_VENCER".equals(criterio)) {

            return tareas.stream()
                    .filter(tarea -> clasificarVencimiento(
                            tarea, hoy).name().equals(criterio))
                    .toList();
        }

        if ("A_TIEMPO".equals(criterio)
                || "FUERA_DE_PLAZO".equals(criterio)) {

            List<Tarea> completadas = tareas.stream()
                    .filter(tarea -> "Completada".equals(
                            tarea.getEstado().getNombre()))
                    .filter(tarea -> tarea.getFechaLimite() != null)
                    .toList();

            List<Long> idsTarea = completadas.stream()
                    .map(Tarea::getIdTarea)
                    .toList();

            Map<Long, LocalDate> fechas = obtenerFechasFinalizacion(idsTarea);

            return completadas.stream()
                    .filter(tarea -> clasificarCumplimiento(
                            tarea,
                            fechas.get(tarea.getIdTarea())).name().equals(criterio))
                    .toList();
        }

        throw new IllegalArgumentException(
                "El criterio de cumplimiento no es válido.");
    }
}