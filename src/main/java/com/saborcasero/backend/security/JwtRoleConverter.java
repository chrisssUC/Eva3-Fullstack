package com.saborcasero.backend.security;

import com.saborcasero.backend.model.Usuario;
import com.saborcasero.backend.repository.UsuarioRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class JwtRoleConverter
        implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UsuarioRepository usuarioRepository;
    private final SesionService sesiones;

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {

        Long id;

        try {
            id = Long.valueOf(jwt.getSubject());
        } catch (NumberFormatException e) {
            throw new InvalidBearerTokenException("Token invalido");
        }

        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new InvalidBearerTokenException(
                        "Usuario no encontrado"));

        if (!usuario.isActivo()) {
            throw new InvalidBearerTokenException(
                    "Usuario desactivado");
        }

        String sesionId = jwt.getClaimAsString("sid");
        if (sesionId == null || !sesiones.vigente(sesionId, id)) {
            throw new InvalidBearerTokenException("Sesion no disponible");
        }

        SimpleGrantedAuthority permiso =
                new SimpleGrantedAuthority(
                        "ROLE_" + usuario.getRol().name());

        return new JwtAuthenticationToken(
                jwt, List.of(permiso));
    }
}