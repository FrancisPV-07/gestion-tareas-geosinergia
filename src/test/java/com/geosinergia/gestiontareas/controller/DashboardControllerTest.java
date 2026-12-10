package com.geosinergia.gestiontareas.controller;

import static org.mockito.Mockito.*;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.geosinergia.gestiontareas.dto.IndicadoresGeneralesDashboard;
import com.geosinergia.gestiontareas.dto.ResumenDashboard;
import com.geosinergia.gestiontareas.entity.Usuario;
import com.geosinergia.gestiontareas.repository.UsuarioRepository;
import com.geosinergia.gestiontareas.service.DashboardService;

@SpringBootTest
@AutoConfigureMockMvc
class DashboardControllerTest {

        @Autowired
        private MockMvc mockMvc;

        @MockitoBean
        private DashboardService dashboardService;

        @Autowired
        private UsuarioRepository usuarioRepository;

        // HU-13: Acceso autorizado del coordinador.

        @Test
        void coordinadorPuedeAccederAlDashboard() throws Exception {

                String correo = correoActivo("COORDINADOR");

                ResumenDashboard resumen = new ResumenDashboard(

                                new IndicadoresGeneralesDashboard(
                                                0L, 0L, 0L, 0L, 0L, 0L, 0L),

                                List.of(),

                                new ResumenDashboard.Cumplimiento(
                                                0L, 0L, 0L, null),

                                List.of(),

                                List.of());

                when(dashboardService.obtenerResumenDashboard())
                                .thenReturn(resumen);

                mockMvc.perform(get("/dashboard")
                                .with(user(correo)
                                                .roles("COORDINADOR")))

                                .andExpect(status().isOk())

                                .andExpect(view().name("dashboard/index"))

                                .andExpect(model().attribute(
                                                "resumenDashboard", resumen));

                verify(dashboardService, times(1))
                                .obtenerResumenDashboard();

                verifyNoMoreInteractions(dashboardService);
        }

        // HU-13: Restringir acceso al colaborador.

        @Test
        void colaboradorNoPuedeAccederAlDashboard() throws Exception {

                mockMvc.perform(get("/dashboard")
                                .with(user("colaborador@prueba.test")
                                                .roles("COLABORADOR")))

                                .andExpect(status().isForbidden());

                verifyNoInteractions(dashboardService);
        }

        // HU-13: Requerir autenticación.

        @Test
        void usuarioAnonimoDebeSerRedirigidoAlLogin() throws Exception {

                mockMvc.perform(get("/dashboard"))

                                .andExpect(status().is3xxRedirection())

                                .andExpect(redirectedUrl("/login"));

                verifyNoInteractions(dashboardService);
        }

        // Obtener usuario activo para la prueba autorizada.

        private String correoActivo(String rol) {

                return usuarioRepository
                                .findByRol_NombreOrderByApellidosAsc(rol)
                                .stream()
                                .filter(usuario -> Boolean.TRUE.equals(
                                                usuario.getActivo()))
                                .map(Usuario::getCorreo)
                                .findFirst()
                                .orElseThrow(() -> new IllegalStateException(
                                                "No existe usuario activo con rol " + rol));
        }

        @Test
        void debeRenderizarDashboardConDatosYEnlaces() throws Exception {

                var coordinador = usuarioRepository
                                .findByRol_NombreOrderByApellidosAsc("COORDINADOR")
                                .stream()
                                .filter(usuario -> Boolean.TRUE.equals(
                                                usuario.getActivo()))
                                .findFirst()
                                .orElseThrow();

                var resumen = new ResumenDashboard(

                                new IndicadoresGeneralesDashboard(
                                                10L, 5L, 4L, 1L, 2L, 1L, 1L),

                                List.of(
                                                new ResumenDashboard.Distribucion(
                                                                1L, "Pendiente", 2L),
                                                new ResumenDashboard.Distribucion(
                                                                2L, "En proceso", 2L),
                                                new ResumenDashboard.Distribucion(
                                                                3L, "En revisión", 1L),
                                                new ResumenDashboard.Distribucion(
                                                                4L, "Completada", 4L),
                                                new ResumenDashboard.Distribucion(
                                                                5L, "Cancelada", 1L)),

                                new ResumenDashboard.Cumplimiento(
                                                3L, 1L, 4L, 75.0),

                                List.of(
                                                new ResumenDashboard.Distribucion(
                                                                1L, "Alta", 4L),
                                                new ResumenDashboard.Distribucion(
                                                                2L, "Media", 3L),
                                                new ResumenDashboard.Distribucion(
                                                                3L, "Baja", 2L),
                                                new ResumenDashboard.Distribucion(
                                                                0L, "Sin prioridad", 1L)),

                                List.of(
                                                new ResumenDashboard.ResumenColaborador(
                                                                99L,
                                                                "Colaborador de prueba",
                                                                true,
                                                                5L, 2L, 1L, 4L)));

                when(dashboardService.obtenerResumenDashboard())
                                .thenReturn(resumen);

                mockMvc.perform(get("/dashboard")
                                .with(user(coordinador.getCorreo())
                                                .roles("COORDINADOR")))

                                .andExpect(status().isOk())
                                .andExpect(view().name("dashboard/index"))

                                // Verificar indicadores renderizados.

                                .andExpect(content().string(
                                                containsString("75,0%")))

                                .andExpect(content().string(
                                                containsString("Colaborador de prueba")))

                                // Enlaces de indicadores generales.

                                .andExpect(content().string(
                                                containsString("href=\"/tareas/administrar\"")))

                                .andExpect(content().string(
                                                containsString("/tareas/administrar?idEstado=0")))

                                .andExpect(content().string(
                                                containsString("/tareas/administrar?idEstado=4")))

                                .andExpect(content().string(
                                                containsString("/tareas/administrar?idEstado=5")))

                                .andExpect(content().string(
                                                containsString("/tareas/administrar?idResponsable=0")))

                                // Enlaces de vencimiento y cumplimiento.

                                .andExpect(content().string(
                                                containsString("/tareas/administrar?cumplimiento=VENCIDA")))

                                .andExpect(content().string(
                                                containsString("/tareas/administrar?cumplimiento=PROXIMA_A_VENCER")))

                                .andExpect(content().string(
                                                containsString("/tareas/administrar?cumplimiento=A_TIEMPO")))

                                .andExpect(content().string(
                                                containsString("/tareas/administrar?cumplimiento=FUERA_DE_PLAZO")))

                                // Enlaces de distribucion por estado.

                                .andExpect(content().string(
                                                containsString("/tareas/administrar?idEstado=1")))

                                .andExpect(content().string(
                                                containsString("/tareas/administrar?idEstado=2")))

                                .andExpect(content().string(
                                                containsString("/tareas/administrar?idEstado=3")))

                                // Enlaces de distribucion por prioridad.

                                .andExpect(content().string(
                                                containsString("/tareas/administrar?idPrioridad=1")))

                                .andExpect(content().string(
                                                containsString("/tareas/administrar?idPrioridad=2")))

                                .andExpect(content().string(
                                                containsString("/tareas/administrar?idPrioridad=3")))

                                .andExpect(content().string(
                                                containsString("/tareas/administrar?idPrioridad=0")))

                                // Enlace del resumen por colaborador.

                                .andExpect(content().string(
                                                containsString("/tareas/administrar?idResponsable=99")));

                verify(dashboardService).obtenerResumenDashboard();
        }

}
