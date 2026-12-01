package com.geosinergia.gestiontareas.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import com.geosinergia.gestiontareas.entity.*;
import com.geosinergia.gestiontareas.repository.*;

@ExtendWith(MockitoExtension.class)
class TareaServiceRevisionTest {
    @Mock private TareaRepository tareaRepository;
    @Mock private EstadoTareaRepository estadoTareaRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private PrioridadRepository prioridadRepository;
    @Mock private HistorialTareaService historialTareaService;
    @Mock private ObservacionRepository observacionRepository;
    @InjectMocks private TareaService tareaService;
    private static final String CORREO = "actor@prueba.test";

    private Usuario usuario(long id, String rol, boolean activo) {
        Rol r = new Rol(); r.setNombre(rol);
        Usuario u = new Usuario(); u.setIdUsuario(id); u.setRol(r); u.setActivo(activo);
        return u;
    }
    private EstadoTarea estado(String nombre) {
        EstadoTarea e = new EstadoTarea(); e.setNombre(nombre); return e;
    }
    private Tarea preparar(Usuario actor, Usuario responsable, String origen) {
        Tarea t = new Tarea(); t.setIdTarea(10L); t.setResponsable(responsable);
        t.setEstado(estado(origen)); t.setTitulo("Original"); t.setDescripcion("Detalle");
        when(usuarioRepository.findByCorreo(CORREO)).thenReturn(Optional.of(actor));
        when(tareaRepository.findByIdTareaParaActualizar(10L)).thenReturn(Optional.of(t));
        return t;
    }
    private void prepararDestino(Tarea t, String destino) {
        when(estadoTareaRepository.findByNombre(destino)).thenReturn(Optional.of(estado(destino)));
        when(tareaRepository.save(t)).thenReturn(t);
    }
    private void comprobarCambio(Tarea t, Usuario actor, String origen, String destino, String motivo) {
        assertEquals(destino, t.getEstado().getNombre());
        assertEquals("Original", t.getTitulo());
        assertEquals("Detalle", t.getDescripcion());
        verify(tareaRepository).save(t);
        verify(historialTareaService).registrarEvento(t, actor, "CAMBIO_ESTADO",
                Map.of("estado", origen), Map.of("estado", destino), motivo);
        verifyNoMoreInteractions(historialTareaService);
    }
    private void sinCambios() {
        verify(tareaRepository, never()).save(any(Tarea.class));
        verifyNoInteractions(historialTareaService, observacionRepository, estadoTareaRepository);
    }
    @Test void responsableEnviaRevision() {
        Usuario u = usuario(2, "COLABORADOR", true);
        Tarea t = preparar(u, u, "En proceso"); prepararDestino(t, "En revisión");
        assertSame(t, tareaService.enviarTareaRevision(10L, CORREO));
        comprobarCambio(t, u, "En proceso", "En revisión", null);
        assertSame(u, t.getResponsable()); verifyNoInteractions(observacionRepository);
    }
    @Test void coordinadorAprueba() {
        Usuario u = usuario(1, "COORDINADOR", true);
        Usuario responsable = usuario(2, "COLABORADOR", true);
        Tarea t = preparar(u, responsable, "En revisión"); prepararDestino(t, "Completada");
        tareaService.aprobarTarea(10L, CORREO);
        comprobarCambio(t, u, "En revisión", "Completada", null);
        assertSame(responsable, t.getResponsable()); verifyNoInteractions(observacionRepository);
    }
    @Test
    void coordinadorDevuelveConObservacion() {
        Usuario u = usuario(1, "COORDINADOR", true);
        Usuario responsable = usuario(2, "COLABORADOR", true);

        Tarea t = preparar(u, responsable, "En revisión");
        prepararDestino(t, "En proceso");

        tareaService.devolverTarea(10L, "  Corregir informe  ", CORREO);

        comprobarCambio(t, u, "En revisión", "En proceso", "Corregir informe");

        assertSame(responsable, t.getResponsable());

        ArgumentCaptor<Observacion> captor =
                ArgumentCaptor.forClass(Observacion.class);

        verify(observacionRepository).save(captor.capture());

        assertSame(t, captor.getValue().getTarea());
        assertSame(u, captor.getValue().getUsuario());
        assertEquals("Corregir informe", captor.getValue().getContenido());

        // Validar tipo de observacion
        assertEquals(TipoObservacion.DEVOLUCION,
                captor.getValue().getTipoObservacion());
    }
    @Test void otroColaboradorNoEnvia() {
        Usuario u = usuario(3, "COLABORADOR", true);
        Tarea t = preparar(u, usuario(2, "COLABORADOR", true), "En proceso");
        assertThrows(AccessDeniedException.class, () -> tareaService.enviarTareaRevision(10L, CORREO));
        assertEquals("En proceso", t.getEstado().getNombre()); sinCambios();
    }
    @Test void colaboradorNoApruebaNiDevuelve() {
        when(usuarioRepository.findByCorreo(CORREO)).thenReturn(Optional.of(usuario(2, "COLABORADOR", true)));
        assertThrows(AccessDeniedException.class, () -> tareaService.aprobarTarea(10L, CORREO));
        assertThrows(AccessDeniedException.class, () -> tareaService.devolverTarea(10L, "Corregir", CORREO));
        sinCambios();
    }
    @Test void coordinadorNoEnvia() {
        when(usuarioRepository.findByCorreo(CORREO)).thenReturn(Optional.of(usuario(1, "COORDINADOR", true)));
        assertThrows(AccessDeniedException.class, () -> tareaService.enviarTareaRevision(10L, CORREO)); sinCambios();
    }
    @Test void coordinadorInactivoNoAprueba() {
        when(usuarioRepository.findByCorreo(CORREO)).thenReturn(Optional.of(usuario(1, "COORDINADOR", false)));
        assertThrows(AccessDeniedException.class, () -> tareaService.aprobarTarea(10L, CORREO)); sinCambios();
    }
    @Test void sinResponsableNoEnvia() {
        preparar(usuario(2, "COLABORADOR", true), null, "En proceso");
        assertThrows(AccessDeniedException.class, () -> tareaService.enviarTareaRevision(10L, CORREO)); sinCambios();
    }
    @Test void pendienteNoEnviaRevision() {
        Usuario u = usuario(2, "COLABORADOR", true); preparar(u, u, "Pendiente");
        assertThrows(IllegalArgumentException.class, () -> tareaService.enviarTareaRevision(10L, CORREO)); sinCambios();
    }
    @Test void enProcesoNoSeApruebaNiDevuelve() {
        preparar(usuario(1, "COORDINADOR", true), usuario(2, "COLABORADOR", true), "En proceso");
        assertThrows(IllegalArgumentException.class, () -> tareaService.aprobarTarea(10L, CORREO));
        assertThrows(IllegalArgumentException.class, () -> tareaService.devolverTarea(10L, "Corregir", CORREO)); sinCambios();
    }
    @Test void devolucionRechazaObservacionInvalida() {
        for (String texto : new String[]{null, "", "   ", "a".repeat(501)}) {
            assertThrows(IllegalArgumentException.class, () -> tareaService.devolverTarea(10L, texto, CORREO));
        }
        sinCambios(); verifyNoInteractions(usuarioRepository);
    }
    @Test void estadosFinalesNoSeModifican() {
        Usuario u = usuario(1, "COORDINADOR", true);
        Tarea t = preparar(u, usuario(2, "COLABORADOR", true), "Completada");
        assertThrows(IllegalArgumentException.class, () -> tareaService.aprobarTarea(10L, CORREO));
        assertThrows(IllegalArgumentException.class, () -> tareaService.devolverTarea(10L, "Corregir", CORREO));
        t.setEstado(estado("Cancelada"));
        assertThrows(IllegalArgumentException.class, () -> tareaService.aprobarTarea(10L, CORREO));
        assertThrows(IllegalArgumentException.class, () -> tareaService.devolverTarea(10L, "Corregir", CORREO)); sinCambios();
    }
}
