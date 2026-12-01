package com.geosinergia.gestiontareas.controller;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.NoSuchElementException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.geosinergia.gestiontareas.service.TareaService;
import com.geosinergia.gestiontareas.repository.UsuarioRepository;
import com.geosinergia.gestiontareas.entity.Usuario;

@SpringBootTest
@AutoConfigureMockMvc
class TareaEstadoSeguridadTest {

    private static final String CORREO = "actor@prueba.test";
    private static final long ID = 10L;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TareaService tareaService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    private String correoActivo(String rol) {
        return usuarioRepository
                .findByRol_NombreOrderByApellidosAsc(rol)
                .stream()
                .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                .map(Usuario::getCorreo)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No existe usuario activo con rol " + rol));
    }

    private String ruta(String accion) {
        return "/tareas/" + ID + "/" + accion;
    }

    @ParameterizedTest
    @ValueSource(strings = {"iniciar", "enviar-revision", "aprobar", "devolver"})
    void anonimoNoPuedeEjecutarTransicion(String accion) throws Exception {
        mockMvc.perform(post(ruta(accion)).with(csrf()))
                .andExpect(status().is3xxRedirection());
        verifyNoInteractions(tareaService);
    }

    @ParameterizedTest
    @CsvSource({"iniciar,COORDINADOR", "enviar-revision,COORDINADOR",
            "aprobar,COLABORADOR", "devolver,COLABORADOR"})
    void rolIncorrectoNoPuedeEjecutarTransicion(String accion, String rol) throws Exception {
        mockMvc.perform(post(ruta(accion)).with(user(CORREO).roles(rol)).with(csrf()))
                .andExpect(status().isForbidden());
        verifyNoInteractions(tareaService);
    }

    @ParameterizedTest
    @CsvSource({"iniciar,COLABORADOR", "enviar-revision,COLABORADOR",
            "aprobar,COORDINADOR", "devolver,COORDINADOR"})
    void usuarioAutorizadoSinCsrfNoPuedeEjecutarTransicion(String accion, String rol) throws Exception {
        mockMvc.perform(post(ruta(accion)).with(user(CORREO).roles(rol)))
                .andExpect(status().isForbidden());
        verifyNoInteractions(tareaService);
    }

    @Test
    void iniciarTareaDelegaAlServicioYRedirige() throws Exception {
        String correo = correoActivo("COLABORADOR");
        mockMvc.perform(post(ruta("iniciar"))
                        .with(user(correo).roles("COLABORADOR")).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/tareas/10/detalle"))
                .andExpect(flash().attribute("exito", "Tarea iniciada correctamente."));
        verify(tareaService).iniciarTarea(ID, correo);
        verifyNoMoreInteractions(tareaService);
    }

    @Test
    void enviarTareaRevisionDelegaAlServicioYRedirige() throws Exception {
        String correo = correoActivo("COLABORADOR");
        mockMvc.perform(post(ruta("enviar-revision"))
                        .with(user(correo).roles("COLABORADOR")).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/tareas/10/detalle"))
                .andExpect(flash().attribute("exito", "Tarea enviada a revisión correctamente."));
        verify(tareaService).enviarTareaRevision(ID, correo);
        verifyNoMoreInteractions(tareaService);
    }

    @Test
    void aprobarTareaDelegaAlServicioYRedirige() throws Exception {
        String correo = correoActivo("COORDINADOR");
        mockMvc.perform(post(ruta("aprobar"))
                        .with(user(correo).roles("COORDINADOR")).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/tareas/10/detalle"))
                .andExpect(flash().attribute("exito", "Tarea aprobada correctamente."));
        verify(tareaService).aprobarTarea(ID, correo);
        verifyNoMoreInteractions(tareaService);
    }

    @Test
    void devolverTareaDelegaAlServicioYRedirige() throws Exception {
        String correo = correoActivo("COORDINADOR");
        mockMvc.perform(post(ruta("devolver"))
                        .with(user(correo).roles("COORDINADOR")).with(csrf()).param("observacion", "Corregir datos de la tarea"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/tareas/10/detalle"))
                .andExpect(flash().attribute("exito", "Tarea devuelta para corrección correctamente."));
        verify(tareaService).devolverTarea(ID, "Corregir datos de la tarea", correo);
        verifyNoMoreInteractions(tareaService);
    }

    @Test
    void transicionInvalidaMuestraErrorSinExito() throws Exception {
        String correo = correoActivo("COLABORADOR");
        when(tareaService.iniciarTarea(ID, correo))
                .thenThrow(new IllegalArgumentException("El estado actual no permite iniciar la tarea."));
        mockMvc.perform(post(ruta("iniciar")).with(user(correo).roles("COLABORADOR")).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/tareas/10/detalle"))
                .andExpect(flash().attribute("error", "El estado actual no permite iniciar la tarea."))
                .andExpect(flash().attributeCount(1));
        verify(tareaService).iniciarTarea(ID, correo);
    }

    @Test
    void colaboradorAjenoRecibe403() throws Exception {
        String correo = correoActivo("COLABORADOR");
        when(tareaService.enviarTareaRevision(ID, correo))
                .thenThrow(new AccessDeniedException("No tiene permisos sobre esta tarea."));
        mockMvc.perform(post(ruta("enviar-revision")).with(user(correo).roles("COLABORADOR")).with(csrf()))
                .andExpect(status().isForbidden());
        verify(tareaService).enviarTareaRevision(ID, correo);
    }

    @Test
    void tareaInexistenteRecibe404() throws Exception {
        String correo = correoActivo("COORDINADOR");
        when(tareaService.aprobarTarea(ID, correo)).thenThrow(new NoSuchElementException());
        mockMvc.perform(post(ruta("aprobar")).with(user(correo).roles("COORDINADOR")).with(csrf()))
                .andExpect(status().isNotFound());
        verify(tareaService).aprobarTarea(ID, correo);
    }
}
