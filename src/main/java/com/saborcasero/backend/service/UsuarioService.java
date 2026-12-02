package com.saborcasero.backend.service;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.saborcasero.backend.dto.RegistroRequest;
import com.saborcasero.backend.dto.UsuarioResponse;
import com.saborcasero.backend.dto.ActualizarUsuarioRequest;
import com.saborcasero.backend.dto.CrearUsuarioRequest;
import com.saborcasero.backend.dto.LoginRequest;
import com.saborcasero.backend.model.Rol;
import com.saborcasero.backend.model.Usuario;
import com.saborcasero.backend.repository.UsuarioRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    // Listar usuarios
    public List<Usuario> listar() {
        return usuarioRepository.findAll();
    }

    // Buscar usuario por ID
    public Usuario buscarPorId(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Usuario no encontrado"));
    }

    // Buscar usuario por correo
    public Usuario buscarPorEmail(String email) {
        return usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Usuario no encontrado"));
    }

    public List<UsuarioResponse> listarAdmin() {
        return usuarioRepository.findAll().stream()
                .map(UsuarioResponse::desde)
                .toList();
    }

    public UsuarioResponse buscarAdmin(Long id) {
        return UsuarioResponse.desde(buscarPorId(id));
    }

    @Transactional
    public UsuarioResponse crearAdmin(CrearUsuarioRequest solicitud) {
        String email = solicitud.email().trim().toLowerCase(Locale.ROOT);
        validarEmailDisponible(email, null);
        validarPassword(solicitud.password());

        Usuario usuario = new Usuario();
        usuario.setNombre(solicitud.nombre().trim());
        usuario.setEmail(email);
        usuario.setPassword(passwordEncoder.encode(solicitud.password()));
        usuario.setTelefono(solicitud.telefono());
        usuario.setDireccion(solicitud.direccion());
        usuario.setRol(solicitud.rol());
        usuario.setActivo(true);

        return UsuarioResponse.desde(usuarioRepository.save(usuario));
    }

    @Transactional
    public UsuarioResponse actualizarAdmin(Long id, ActualizarUsuarioRequest solicitud, Long administradorId) {
        Usuario usuario = buscarPorId(id);
        String email = solicitud.email().trim().toLowerCase(Locale.ROOT);
        validarEmailDisponible(email, id);

        if (Objects.equals(id, administradorId)
                && (!solicitud.activo() || solicitud.rol() != Rol.ADMINISTRADOR)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "No puedes desactivar ni cambiar el rol de tu propia cuenta");
        }

        protegerUltimoAdministrador(usuario, solicitud.rol(), solicitud.activo());

        usuario.setNombre(solicitud.nombre().trim());
        usuario.setEmail(email);
        usuario.setTelefono(solicitud.telefono());
        usuario.setDireccion(solicitud.direccion());
        usuario.setRol(solicitud.rol());
        usuario.setActivo(solicitud.activo());

        if (solicitud.password() != null && !solicitud.password().isBlank()) {
            validarPassword(solicitud.password());
            usuario.setPassword(passwordEncoder.encode(solicitud.password()));
        }

        return UsuarioResponse.desde(usuarioRepository.save(usuario));
    }

    @Transactional
    public void eliminarAdmin(Long id, Long administradorId) {
        Usuario usuario = buscarPorId(id);
        if (Objects.equals(id, administradorId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "No puedes desactivar tu propia cuenta");
        }

        protegerUltimoAdministrador(usuario, usuario.getRol(), false);
        usuario.setActivo(false);
        usuarioRepository.save(usuario);
    }

    private void validarEmailDisponible(String email, Long idActual) {
        boolean duplicado = idActual == null
                ? usuarioRepository.existsByEmailIgnoreCase(email)
                : usuarioRepository.existsByEmailIgnoreCaseAndIdNot(email, idActual);
        if (duplicado) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "El correo ya está registrado");
        }
    }

    private void protegerUltimoAdministrador(Usuario usuario, Rol rolNuevo, boolean activoNuevo) {
        boolean dejaDeSerAdministrador = usuario.getRol() == Rol.ADMINISTRADOR
                && usuario.isActivo()
                && (rolNuevo != Rol.ADMINISTRADOR || !activoNuevo);
        if (dejaDeSerAdministrador
                && usuarioRepository.countByRolAndActivoTrue(Rol.ADMINISTRADOR) <= 1) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "No se puede desactivar ni cambiar el rol del último administrador activo");
        }
    }

    private void validarPassword(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La contraseña supera los 72 bytes");
        }
    }

    // Buscar usuarios por rol
    public List<Usuario> buscarPorRol(Rol rol) {
        return usuarioRepository.findByRol(rol);
    }

    // Verificar si existe un correo
    public boolean existeEmail(String email) {
        return usuarioRepository.existsByEmail(email);
    }

    // Registrar un nuevo cliente
    @Transactional
    public UsuarioResponse registrar(RegistroRequest solicitud) {

        String email = solicitud.email()
                .trim()
                .toLowerCase(Locale.ROOT);

        if (usuarioRepository.existsByEmail(email)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "El correo ya está registrado");
        }

        validarPassword(solicitud.password());

        Usuario usuario = new Usuario();

        usuario.setNombre(solicitud.nombre());
        usuario.setEmail(email);

        usuario.setPassword(
                passwordEncoder.encode(solicitud.password()));

        usuario.setTelefono(solicitud.telefono());
        usuario.setDireccion(solicitud.direccion());

        usuario.setRol(Rol.CLIENTE);
        usuario.setActivo(true);

        Usuario guardado = usuarioRepository.save(usuario);

        return UsuarioResponse.desde(guardado);
    }

    // Iniciar sesión y generar token JWT
    public Usuario iniciarSesion(LoginRequest solicitud) {

        String email = solicitud.email()
                .trim()
                .toLowerCase(Locale.ROOT);

        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Credenciales incorrectas"));

        if (!usuario.isActivo()
                || solicitud.password()
                    .getBytes(StandardCharsets.UTF_8).length > 72
                || !passwordEncoder.matches(
                        solicitud.password(),
                        usuario.getPassword())) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Credenciales incorrectas");
        }

        return usuario;
    }
}