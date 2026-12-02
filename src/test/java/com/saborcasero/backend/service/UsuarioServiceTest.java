package com.saborcasero.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import com.saborcasero.backend.dto.ActualizarUsuarioRequest;
import com.saborcasero.backend.dto.CrearUsuarioRequest;
import com.saborcasero.backend.model.Rol;
import com.saborcasero.backend.model.Usuario;
import com.saborcasero.backend.repository.UsuarioRepository;

class UsuarioServiceTest {

    private final UsuarioRepository repository = org.mockito.Mockito.mock(UsuarioRepository.class);
    private final PasswordEncoder passwordEncoder = org.mockito.Mockito.mock(PasswordEncoder.class);
    private final UsuarioService service = new UsuarioService(repository, passwordEncoder);

    @Test
    void creaUsuarioConCorreoNormalizadoYContrasenaCifrada() {
        when(repository.existsByEmailIgnoreCase("ana@example.cl")).thenReturn(false);
        when(passwordEncoder.encode("clave-segura")).thenReturn("hash-seguro");
        when(repository.save(any(Usuario.class))).thenAnswer(invocacion -> {
            Usuario guardado = invocacion.getArgument(0);
            guardado.setId(8L);
            return guardado;
        });

        var response = service.crearAdmin(new CrearUsuarioRequest(
                " Ana ", " ANA@EXAMPLE.CL ", "clave-segura", null, null, Rol.VENDEDOR));

        assertEquals(8L, response.id());
        assertEquals("ana@example.cl", response.email());
        assertEquals(Rol.VENDEDOR, response.rol());
        verify(passwordEncoder).encode("clave-segura");
        verify(repository).save(any(Usuario.class));
    }

    @Test
    void rechazaCrearUsuarioConCorreoDuplicado() {
        when(repository.existsByEmailIgnoreCase("ana@example.cl")).thenReturn(true);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.crearAdmin(new CrearUsuarioRequest(
                        "Ana", "ana@example.cl", "clave-segura", null, null, Rol.CLIENTE)));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(repository, never()).save(any());
    }

    @Test
    void actualizarContrasenaOpcionalVaciaConservaElHashActual() {
        Usuario usuario = usuario(7L, Rol.CLIENTE);
        usuario.setPassword("hash-anterior");
        when(repository.findById(7L)).thenReturn(Optional.of(usuario));
        when(repository.existsByEmailIgnoreCaseAndIdNot("ana@example.cl", 7L)).thenReturn(false);
        when(repository.save(usuario)).thenReturn(usuario);

        service.actualizarAdmin(7L, new ActualizarUsuarioRequest(
                "Ana", "ana@example.cl", "", null, null, Rol.VENDEDOR, true), 1L);

        assertEquals("hash-anterior", usuario.getPassword());
        assertEquals(Rol.VENDEDOR, usuario.getRol());
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void deleteDesactivaLaCuentaSinBorrarSuHistorial() {
        Usuario usuario = usuario(7L, Rol.CLIENTE);
        when(repository.findById(7L)).thenReturn(Optional.of(usuario));
        when(repository.save(usuario)).thenReturn(usuario);

        service.eliminarAdmin(7L, 1L);

        assertFalse(usuario.isActivo());
        verify(repository).save(usuario);
        verify(repository, never()).delete(any(Usuario.class));
    }

    @Test
    void impideDesactivarLaPropiaCuenta() {
        when(repository.findById(7L)).thenReturn(Optional.of(usuario(7L, Rol.ADMINISTRADOR)));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.eliminarAdmin(7L, 7L));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(repository, never()).save(any());
    }

    @Test
    void impideRetirarElUltimoAdministradorActivo() {
        when(repository.findById(7L)).thenReturn(Optional.of(usuario(7L, Rol.ADMINISTRADOR)));
        when(repository.existsByEmailIgnoreCaseAndIdNot("ana@example.cl", 7L)).thenReturn(false);
        when(repository.countByRolAndActivoTrue(Rol.ADMINISTRADOR)).thenReturn(1L);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.actualizarAdmin(7L, new ActualizarUsuarioRequest(
                        "Ana", "ana@example.cl", "", null, null, Rol.CLIENTE, true), 1L));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(repository, never()).save(any());
    }

    private Usuario usuario(Long id, Rol rol) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setNombre("Ana");
        usuario.setEmail("ana@example.cl");
        usuario.setPassword("hash");
        usuario.setRol(rol);
        usuario.setActivo(true);
        return usuario;
    }
}
