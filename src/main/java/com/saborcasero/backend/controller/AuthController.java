package com.saborcasero.backend.controller;

import com.saborcasero.backend.dto.RegistroRequest;
import com.saborcasero.backend.dto.UsuarioResponse;
import com.saborcasero.backend.dto.LoginRequest;
import com.saborcasero.backend.dto.LoginResponse;
import com.saborcasero.backend.model.Usuario;
import com.saborcasero.backend.security.SesionService;
import jakarta.servlet.http.HttpServletRequest;
import com.saborcasero.backend.service.UsuarioService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private static final String COOKIE = "sc_refresh";
    private static final String COOKIE_PATH = "/api/v1/sesion";
    private static final String HEADER_SESION = "X-Sabor-Sesion";
    private final UsuarioService usuarioService;
    private final SesionService sesiones;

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
            @Valid @RequestBody LoginRequest solicitud,
            @CookieValue(name = COOKIE, required = false) String cookie,
            HttpServletRequest peticion) {
        Usuario usuario = usuarioService.iniciarSesion(solicitud);
        return entregar(sesiones.abrir(usuario, cookie), peticion);
    }

    @PostMapping("/renovar")
    public ResponseEntity<LoginResponse> renovar(
            @RequestHeader(name = HEADER_SESION, required = false) String cabecera,
            @CookieValue(name = COOKIE, required = false) String cookie,
            HttpServletRequest peticion) {
        validarCabecera(cabecera);
        var renovacion = sesiones.renovar(cookie);
        if (renovacion == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .cacheControl(CacheControl.noStore())
                    .header(HttpHeaders.SET_COOKIE, cookie("", 0, peticion))
                    .build();
        }
        return entregar(renovacion, peticion);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> cerrarSesion(
            @RequestHeader(name = HEADER_SESION, required = false) String cabecera,
            @CookieValue(name = COOKIE, required = false) String cookie,
            HttpServletRequest peticion) {
        validarCabecera(cabecera);
        sesiones.cerrar(cookie);
        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, cookie("", 0, peticion))
                .build();
    }

    private void validarCabecera(String cabecera) {
        if (!"1".equals(cabecera)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    private ResponseEntity<LoginResponse> entregar(SesionService.Renovacion renovacion, HttpServletRequest peticion) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, cookie(renovacion.cookie(), renovacion.duracion(), peticion))
                .body(renovacion.acceso());
    }

    private String cookie(String valor, long duracion, HttpServletRequest peticion) {
        boolean local = loopback(peticion.getServerName()) && loopback(peticion.getRemoteAddr());
        return ResponseCookie.from(COOKIE, valor)
                .httpOnly(true).secure(peticion.isSecure() || !local).sameSite("Strict")
                .path(COOKIE_PATH).maxAge(duracion).build().toString();
    }

    private boolean loopback(String host) {
        return "localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host)
                || "::1".equals(host) || "0:0:0:0:0:0:0:1".equals(host) || "[::1]".equals(host);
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