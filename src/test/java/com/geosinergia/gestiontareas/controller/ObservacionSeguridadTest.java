package com.geosinergia.gestiontareas.controller;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import com.geosinergia.gestiontareas.entity.Usuario;
import com.geosinergia.gestiontareas.repository.UsuarioRepository;
import com.geosinergia.gestiontareas.service.ObservacionService;

@SpringBootTest
@AutoConfigureMockMvc
class ObservacionSeguridadTest {
    private static final long ID = 10L;
    private static final String RUTA = "/tareas/10/observaciones";
    private static final String TEXTO = "Validación de observación";
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @MockitoBean
    private ObservacionService observacionService;

    private String correoActivo(String rol) {
        return usuarioRepository.findByRol_NombreOrderByApellidosAsc(rol).stream()
                .filter(u -> Boolean.TRUE.equals(u.getActivo())).map(Usuario::getCorreo)
                .findFirst().orElseThrow(() -> new IllegalStateException("No hay usuario activo: " + rol));
    }

    @Test
    void anonimoNoRegistra() throws Exception {
        mockMvc.perform(post(RUTA).with(csrf()).param("contenido", TEXTO))
                .andExpect(status().is3xxRedirection());
        verifyNoInteractions(observacionService);
    }

    @Test
    void rolNoPermitidoRecibe403() throws Exception {
        mockMvc.perform(post(RUTA).with(user("actor@prueba.test").roles("OTRO")).with(csrf()).param("contenido", TEXTO))
                .andExpect(status().isForbidden());
        verifyNoInteractions(observacionService);
    }

    @ParameterizedTest
    @ValueSource(strings = { "COORDINADOR", "COLABORADOR" })
    void sinCsrfRecibe403(String rol) throws Exception {
        mockMvc.perform(post(RUTA).with(user(correoActivo(rol)).roles(rol)).param("contenido", TEXTO))
                .andExpect(status().isForbidden());
        verifyNoInteractions(observacionService);
    }

    @ParameterizedTest
    @ValueSource(strings = { "COORDINADOR", "COLABORADOR" })
    void registraConAutorDeSesion(String rol) throws Exception {
        String correo = correoActivo(rol);
        mockMvc.perform(post(RUTA).with(user(correo).roles(rol)).with(csrf())
                .param("contenido", TEXTO).param("correoUsuario", "otro@prueba.test"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/tareas/10/detalle"))
                .andExpect(flash().attribute(
                        "exito", "Observación registrada correctamente."))
                .andExpect(flash().attribute("abrirObservaciones", true))
                .andExpect(flash().attributeCount(2));
        verify(observacionService).registrar(ID, TEXTO, correo);
        verifyNoMoreInteractions(observacionService);
    }

    @Test
    void errorDeValidacionRedirigeSinExito() throws Exception {
        String correo = correoActivo("COORDINADOR");
        doThrow(new IllegalArgumentException("La observación es obligatoria."))
                .when(observacionService).registrar(ID, " ", correo);
        mockMvc.perform(post(RUTA).with(user(correo).roles("COORDINADOR")).with(csrf()).param("contenido", " "))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/tareas/10/detalle"))
                .andExpect(flash().attribute(
                        "error", "La observación es obligatoria."))
                .andExpect(flash().attribute("abrirObservaciones", true))
                .andExpect(flash().attributeCount(2));
        verify(observacionService).registrar(ID, " ", correo);
    }

    @Test
    void colaboradorAjenoRecibe403() throws Exception {
        String correo = correoActivo("COLABORADOR");
        doThrow(new AccessDeniedException("Sin permisos"))
                .when(observacionService).registrar(ID, TEXTO, correo);
        mockMvc.perform(post(RUTA).with(user(correo).roles("COLABORADOR")).with(csrf()).param("contenido", TEXTO))
                .andExpect(status().isForbidden());
        verify(observacionService).registrar(ID, TEXTO, correo);
    }

    @Test
    void tareaInexistenteRecibe404() throws Exception {
        String correo = correoActivo("COORDINADOR");
        doThrow(new NoSuchElementException()).when(observacionService).registrar(ID, TEXTO, correo);
        mockMvc.perform(post(RUTA).with(user(correo).roles("COORDINADOR")).with(csrf()).param("contenido", TEXTO))
                .andExpect(status().isNotFound());
        verify(observacionService).registrar(ID, TEXTO, correo);
    }
}
