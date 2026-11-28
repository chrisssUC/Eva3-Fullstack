package com.saborcasero.backend.dto;

import java.util.List;

import com.saborcasero.backend.model.TipoPedido;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CrearPedidoRequest(

        @NotNull
        @Positive
        Long clienteId,

        @NotNull
        TipoPedido tipo,

        String direccion,

        String observaciones,

        @NotEmpty
        List<@NotNull @Valid Item> productos

) {
    public record Item(
            @NotNull @Positive Long productoId,
            @NotNull @Positive Integer cantidad
    ) {}
}