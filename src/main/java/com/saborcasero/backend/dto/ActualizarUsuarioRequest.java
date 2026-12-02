package com.saborcasero.backend.dto;

import com.saborcasero.backend.model.Rol;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ActualizarUsuarioRequest(

        @NotBlank @Size(max = 255) String nombre,

        @NotBlank @Email @Size(max = 255) String email,

        @Size(max = 72) String password,

        @Size(max = 255) String telefono,

        @Size(max = 255) String direccion,

        @NotNull Rol rol,

        boolean activo

) {}
