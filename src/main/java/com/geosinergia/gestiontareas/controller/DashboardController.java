package com.geosinergia.gestiontareas.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.geosinergia.gestiontareas.dto.ResumenDashboard;
import com.geosinergia.gestiontareas.service.DashboardService;

@Controller
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(
            DashboardService dashboardService) {

        this.dashboardService = dashboardService;
    }

    // ==========================================
    // HU-13: MOSTRAR DASHBOARD DEL COORDINADOR
    // ==========================================

    @GetMapping("/dashboard")
    public String mostrarDashboard(Model model) {

        ResumenDashboard resumen =
                dashboardService.obtenerResumenDashboard();

        model.addAttribute("resumenDashboard", resumen);

        return "dashboard/index";
    }
}
