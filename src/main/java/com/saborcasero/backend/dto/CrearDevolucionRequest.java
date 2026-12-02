package com.saborcasero.backend.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CrearDevolucionRequest(

        @NotNull @Positive Long detallePedidoId,

        @NotNull @Positive Integer cantidad,

        @Size(max = 500) String motivo

) {}
