package com.saborcasero.backend.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

public record ProductoRequest(

        @NotBlank String codigo,

        @NotBlank String nombre,

        @NotBlank String categoria,

        @NotNull @Positive BigDecimal precio,

        @NotNull @PositiveOrZero Integer stock,

        @NotNull @Positive Integer tiempoPreparacion

) {}