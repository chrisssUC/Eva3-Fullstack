package com.saborcasero.backend.controller;

import jakarta.servlet.http.Cookie;
import com.saborcasero.backend.model.Rol;
import com.saborcasero.backend.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SesionControllerTest {

    private static final String RENOVAR = "/api/v1/auth/renovar";
    private static final String LOGOUT = "/api/v1/auth/logout";
    private static final String CABECERA = "X-Sabor-Sesion";
    private static final String COOKIE = "sc_refresh";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private UsuarioRepository usuarios;

    @Test
    void renuevaConCookieRotadaYDevuelveElRolVigente() throws Exception {
        Sesion original = iniciar();
        var usuario = usuarios.findByEmail(original.email()).orElseThrow();
        usuario.setRol(Rol.VENDEDOR);
        usuarios.saveAndFlush(usuario);

        var resultado = mvc.perform(post(RENOVAR).header(CABECERA, "1").cookie(original.cookie()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.rol").value("VENDEDOR"))
                .andExpect(jsonPath("$.cookie").doesNotExist())
                .andReturn();
        Sesion nueva = sesion(resultado, original.email());
        assertNotEquals(original.cookie().getValue(), nueva.cookie().getValue());
        assertNotEquals(original.jwt(), nueva.jwt());
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + nueva.jwt()))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/productos").header("Authorization", "Bearer " + nueva.jwt()))
                .andExpect(status().isForbidden());
    }

    @Test
    void reutilizarUnaCookieRotadaRevocaTodaLaSesion() throws Exception {
        Sesion original = iniciar();
        var resultado = mvc.perform(post(RENOVAR).header(CABECERA, "1").cookie(original.cookie()))
                .andExpect(status().isOk()).andReturn();
        Sesion nueva = sesion(resultado, original.email());

        mvc.perform(post(RENOVAR).header(CABECERA, "1").cookie(original.cookie()))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(RENOVAR).header(CABECERA, "1").cookie(nueva.cookie()))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + nueva.jwt()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logoutEliminaLaCookieYRevocaElAcceso() throws Exception {
        Sesion original = iniciar();

        mvc.perform(post(LOGOUT).header(CABECERA, "1").cookie(original.cookie()))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge(COOKIE, 0));
        mvc.perform(post(RENOVAR).header(CABECERA, "1").cookie(original.cookie()))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + original.jwt()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rechazaSesionesExpiradas() throws Exception {
        Sesion original = iniciar();
        String id = original.cookie().getValue().split("[.]")[0];
        jdbc.update("UPDATE sesiones SET expira_en = CURRENT_TIMESTAMP - INTERVAL 1 SECOND WHERE id = ?", id);

        mvc.perform(post(RENOVAR).header(CABECERA, "1").cookie(original.cookie()))
                .andExpect(status().isUnauthorized())
                .andExpect(cookie().maxAge(COOKIE, 0));
    }

    @Test
    void rechazaLaRenovacionDeUnaCuentaDesactivada() throws Exception {
        Sesion original = iniciar();
        var usuario = usuarios.findByEmail(original.email()).orElseThrow();
        usuario.setActivo(false);
        usuarios.saveAndFlush(usuario);

        mvc.perform(post(RENOVAR).header(CABECERA, "1").cookie(original.cookie()))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + original.jwt()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void exigeCabeceraYCookieValidas() throws Exception {
        mvc.perform(post(RENOVAR)).andExpect(status().isForbidden());
        mvc.perform(post(LOGOUT)).andExpect(status().isForbidden());
        mvc.perform(post(RENOVAR).header(CABECERA, "1"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(RENOVAR).header(CABECERA, "1").cookie(new Cookie(COOKIE, "incorrecta")))
                .andExpect(status().isUnauthorized());
    }

    private Sesion iniciar() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        String password = UUID.randomUUID().toString();
        mvc.perform(post("/api/v1/auth/registro").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(java.util.Map.of("nombre", "Cliente de prueba", "email", email, "password", password))))
                .andExpect(status().isCreated());

        var resultado = mvc.perform(post("/api/v1/auth/login").secure(true).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(java.util.Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andExpect(cookie().httpOnly(COOKIE, true))
                .andExpect(cookie().path(COOKIE, "/api/v1/sesion"))
                .andExpect(cookie().secure(COOKIE, true))
                .andExpect(cookie().sameSite(COOKIE, "Strict"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andReturn();
        return sesion(resultado, email);
    }

    private Sesion sesion(MvcResult resultado, String email) throws Exception {
        return new Sesion(resultado.getResponse().getCookie(COOKIE),
                json.readTree(resultado.getResponse().getContentAsString()).get("token").asText(), email);
    }

    private record Sesion(Cookie cookie, String jwt, String email) {}
}
