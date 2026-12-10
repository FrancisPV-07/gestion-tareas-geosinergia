package com.geosinergia.gestiontareas.dto;

public record IndicadoresGeneralesDashboard(

        long totalTareas,
        long tareasActivas,
        long tareasCompletadas,
        long tareasCanceladas,
        long tareasVencidas,
        long tareasProximasAVencer,
        long tareasSinAsignar

) {
}
