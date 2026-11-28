package com.saborcasero.backend.service;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.saborcasero.backend.dto.RegistroRequest;
import com.saborcasero.backend.dto.UsuarioResponse;
import com.saborcasero.backend.dto.LoginRequest;
import com.saborcasero.backend.dto.LoginResponse;
import com.saborcasero.backend.model.Rol;
import com.saborcasero.backend.model.Usuario;
import com.saborcasero.backend.repository.UsuarioRepository;
import com.saborcasero.backend.security.JwtService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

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

        if (solicitud.password()
                .getBytes(StandardCharsets.UTF_8).length > 72) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La contraseña supera los 72 bytes");
        }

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
    public LoginResponse iniciarSesion(LoginRequest solicitud) {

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

        String token = jwtService.generarToken(usuario);

        return new LoginResponse(
                token,
                "Bearer",
                jwtService.getExpiracion(),
                UsuarioResponse.desde(usuario)
        );
    }
}