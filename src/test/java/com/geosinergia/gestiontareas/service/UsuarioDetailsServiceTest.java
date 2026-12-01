package com.geosinergia.gestiontareas.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;

import com.geosinergia.gestiontareas.entity.Rol;
import com.geosinergia.gestiontareas.entity.Usuario;
import com.geosinergia.gestiontareas.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class UsuarioDetailsServiceTest {

    private static final String CORREO = "usuario@prueba.test";

    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private UsuarioDetailsService servicio;

    @ParameterizedTest
    @CsvSource({
        "true, true, true",
        "true, false, false",
        "false, true, false",
        "false, false, false"
    })
    void validaHabilitacionDeUsuarioYRol(
            boolean usuarioActivo,
            boolean rolActivo,
            boolean accesoHabilitado) {

        Rol rol = new Rol();
        rol.setNombre("COLABORADOR");
        rol.setActivo(rolActivo);

        Usuario usuario = new Usuario();
        usuario.setCorreo(CORREO);
        usuario.setPasswordHash("hash-de-prueba");
        usuario.setActivo(usuarioActivo);
        usuario.setRol(rol);

        when(usuarioRepository.findByCorreo(CORREO))
                .thenReturn(Optional.of(usuario));

        UserDetails resultado =
                servicio.loadUserByUsername(CORREO);

        assertEquals(accesoHabilitado, resultado.isEnabled());

        assertEquals(CORREO, resultado.getUsername());

        assertTrue(resultado.getAuthorities().stream()
                .anyMatch(autoridad ->
                        "ROLE_COLABORADOR".equals(
                                autoridad.getAuthority())));
    }
}
