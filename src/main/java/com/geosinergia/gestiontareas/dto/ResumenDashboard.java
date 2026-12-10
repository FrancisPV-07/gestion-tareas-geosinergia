package com.geosinergia.gestiontareas.dto;

import java.util.List;

public record ResumenDashboard(

        IndicadoresGeneralesDashboard indicadoresGenerales,
        List<Distribucion> distribucionPorEstado,
        Cumplimiento cumplimiento,
        List<Distribucion> distribucionPorPrioridad,
        List<ResumenColaborador> resumenPorColaborador

) {

    public record Distribucion(

            Long id,
            String nombre,
            long cantidad

    ) {
    }

    public record Cumplimiento(

            long aTiempo,
            long fueraDePlazo,
            long totalEvaluables,
            Double porcentaje

    ) {
    }

    public record ResumenColaborador(

            Long idColaborador,
            String nombreCompleto,
            boolean activo,
            long tareasActivas,
            long tareasVencidas,
            long tareasProximasAVencer,
            long tareasCompletadas

    ) {
    }
}
