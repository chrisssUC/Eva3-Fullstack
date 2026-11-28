package com.saborcasero.backend.dto;

public record LoginResponse(

        String token,
        String tipo,
        long expiresIn,
        UsuarioResponse usuario

) {}