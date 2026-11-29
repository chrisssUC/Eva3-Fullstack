package com.saborcasero.backend.security;

import com.saborcasero.backend.model.Usuario;
import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class JwtService {

    private final JwtEncoder jwtEncoder;

    @Value("${app.jwt.expiration}")
    private long expiracion;

    public String generarToken(Usuario usuario, String sesionId) {

        Instant ahora = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("saborcasero")
                .issuedAt(ahora)
                .id(UUID.randomUUID().toString())
                .expiresAt(ahora.plusSeconds(expiracion))
                .subject(usuario.getId().toString())
                .claim("sid", sesionId)
                .claim("rol", usuario.getRol().name())
                .build();

        JwsHeader header = JwsHeader
                .with(MacAlgorithm.HS256)
                .build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(header, claims)
        ).getTokenValue();
    }

    public long getExpiracion() {
        return expiracion;
    }
}