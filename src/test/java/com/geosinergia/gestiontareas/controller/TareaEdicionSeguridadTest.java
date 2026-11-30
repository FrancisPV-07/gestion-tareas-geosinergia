package com.geosinergia.gestiontareas.controller;

import static org.springframework.security.test.web.servlet.request
        .SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request
        .MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request
        .MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result
        .MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class TareaEdicionSeguridadTest {

    @Autowired
    private MockMvc mockMvc;

    // ==========================================
    // HU-06: SEGURIDAD HTTP DE EDITAR TAREA
    // ==========================================

    @Test
    void usuarioAnonimoNoPuedeAbrirEdicion()
            throws Exception {

        mockMvc.perform(
                get("/tareas/999999/editar"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    @WithMockUser(roles = "COLABORADOR")
    void colaboradorNoPuedeAbrirEdicion()
            throws Exception {

        mockMvc.perform(
                get("/tareas/999999/editar"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "COLABORADOR")
    void colaboradorNoPuedeGuardarEdicion()
            throws Exception {

        mockMvc.perform(
                post("/tareas/999999/editar")
                        .with(csrf())
                        .param("titulo", "Titulo modificado")
                        .param("descripcion", "Descripcion modificada")
                        .param("accionResponsable", "MANTENER"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "COORDINADOR")
    void coordinadorSinCsrfNoPuedeGuardarEdicion()
            throws Exception {

        mockMvc.perform(
                post("/tareas/999999/editar")
                        .param("titulo", "Titulo modificado")
                        .param("descripcion", "Descripcion modificada")
                        .param("accionResponsable", "MANTENER"))
                .andExpect(status().isForbidden());
    }
}
