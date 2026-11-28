package com.saborcasero.backend.dto;

import jakarta.validation.constraints.*;

public record RegistroRequest(

        @NotBlank
        @Size(max = 255)
        String nombre,

        @NotBlank
        @Email
        @Size(max = 255)
        String email,

        @NotBlank
        @Size(min = 8, max = 72)
        String password,

        @Size(max = 255)
        String telefono,

        @Size(max = 255)
        String direccion

) {}