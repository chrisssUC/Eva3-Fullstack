package com.saborcasero.backend.controller;

import com.saborcasero.backend.dto.RegistroRequest;
import com.saborcasero.backend.dto.UsuarioResponse;
import com.saborcasero.backend.dto.LoginRequest;
import com.saborcasero.backend.dto.LoginResponse;
import com.saborcasero.backend.model.Usuario;
import com.saborcasero.backend.service.UsuarioService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UsuarioService usuarioService;

    // Registrar usuario
    @PostMapping("/registro")
    public ResponseEntity<UsuarioResponse> registrar(
            @Valid @RequestBody RegistroRequest solicitud) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(usuarioService.registrar(solicitud));
    }

    // Iniciar sesion
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> iniciarSesion(
            @Valid @RequestBody LoginRequest solicitud) {

        return ResponseEntity.ok(
                usuarioService.iniciarSesion(solicitud));
    }

    // Obtener usuario autenticado
    @GetMapping("/me")
    public ResponseEntity<UsuarioResponse> usuarioActual(
            @AuthenticationPrincipal Jwt jwt) {

        Long id = Long.valueOf(jwt.getSubject());

        Usuario usuario = usuarioService.buscarPorId(id);

        if (!usuario.isActivo()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Usuario desactivado");
        }

        return ResponseEntity.ok(
                UsuarioResponse.desde(usuario));
    }
}