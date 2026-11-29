package com.saborcasero.backend.security;

import com.saborcasero.backend.dto.LoginResponse;
import com.saborcasero.backend.dto.UsuarioResponse;
import com.saborcasero.backend.model.Usuario;
import com.saborcasero.backend.repository.UsuarioRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class SesionService {

    private static final Duration VIGENCIA = Duration.ofDays(7);
    private static final Pattern FORMATO = Pattern.compile(
            "([0-9a-f-]{36})[.]([0-9]{1,18})[.]([A-Za-z0-9_-]{43})");
    private final JdbcTemplate jdbc;
    private final UsuarioRepository usuarios;
    private final JwtService jwt;
    private final SecretKey clave;

    public SesionService(JdbcTemplate jdbc, UsuarioRepository usuarios, JwtService jwt, SecretKey clave) {
        this.jdbc = jdbc;
        this.usuarios = usuarios;
        this.jwt = jwt;
        this.clave = clave;
    }

    @Transactional
    public Renovacion abrir(Usuario usuario, String cookieAnterior) {
        cerrar(cookieAnterior);
        String id = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO sesiones (id, usuario_id, generacion, expira_en)
                VALUES (?, ?, 0, TIMESTAMPADD(SECOND, ?, CURRENT_TIMESTAMP(6)))
                """, id, usuario.getId(), VIGENCIA.toSeconds());
        return respuesta(usuario, id, 0, VIGENCIA.toSeconds());
    }

    @Transactional
    public Renovacion renovar(String cookie) {
        Token token = validar(cookie);
        if (token == null) return null;

        var sesiones = jdbc.query("""
                SELECT usuario_id, generacion, revocada,
                       TIMESTAMPDIFF(SECOND, CURRENT_TIMESTAMP(6), expira_en) AS restante
                FROM sesiones WHERE id = ? FOR UPDATE
                """, (rs, fila) -> new Sesion(rs.getLong("usuario_id"), rs.getLong("generacion"),
                rs.getBoolean("revocada"), rs.getLong("restante")), token.id());
        if (sesiones.isEmpty()) return null;

        Sesion sesion = sesiones.getFirst();
        if (sesion.revocada() || sesion.restante() <= 0) return null;
        if (token.generacion() < sesion.generacion()) {
            revocar(token.id());
            return null;
        }
        if (token.generacion() != sesion.generacion()) return null;

        Usuario usuario = usuarios.findById(sesion.usuarioId()).filter(Usuario::isActivo).orElse(null);
        if (usuario == null) {
            revocar(token.id());
            return null;
        }

        long nuevaGeneracion = sesion.generacion() + 1;
        jdbc.update("UPDATE sesiones SET generacion = ? WHERE id = ?", nuevaGeneracion, token.id());
        return respuesta(usuario, token.id(), nuevaGeneracion, sesion.restante());
    }

    @Transactional
    public void cerrar(String cookie) {
        Token token = validar(cookie);
        if (token != null) revocar(token.id());
    }

    public boolean vigente(String id, long usuarioId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM sesiones
                    WHERE id = ? AND usuario_id = ? AND revocada = FALSE AND expira_en > CURRENT_TIMESTAMP(6))
                """, Boolean.class, id, usuarioId));
    }

    private void revocar(String id) {
        jdbc.update("UPDATE sesiones SET revocada = TRUE WHERE id = ?", id);
    }

    private Renovacion respuesta(Usuario usuario, String id, long generacion, long restante) {
        String valor = id + "." + generacion;
        var acceso = new LoginResponse(jwt.generarToken(usuario, id), "Bearer", jwt.getExpiracion(),
                UsuarioResponse.desde(usuario));
        return new Renovacion(acceso, valor + "." + firma(valor), restante);
    }

    private Token validar(String cookie) {
        if (cookie == null || cookie.length() > 100) return null;
        var partes = FORMATO.matcher(cookie);
        if (!partes.matches()) return null;

        String valor = partes.group(1) + "." + partes.group(2);
        if (!MessageDigest.isEqual(firma(valor).getBytes(StandardCharsets.US_ASCII),
                partes.group(3).getBytes(StandardCharsets.US_ASCII))) return null;
        return new Token(partes.group(1), Long.parseLong(partes.group(2)));
    }

    private String firma(String valor) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(clave);
            byte[] firma = mac.doFinal(("saborcasero:renovacion:" + valor).getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(firma);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo firmar la renovación.", e);
        }
    }

    public record Renovacion(LoginResponse acceso, String cookie, long duracion) {}
    private record Token(String id, long generacion) {}
    private record Sesion(long usuarioId, long generacion, boolean revocada, long restante) {}
}
