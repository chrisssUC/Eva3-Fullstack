package com.saborcasero.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.saborcasero.backend.model.EstadoPedido;
import com.saborcasero.backend.model.Pedido;
import com.saborcasero.backend.model.TipoPedido;

public record PedidoResponse(

        Long id,
        Long clienteId,
        Long repartidorId,
        LocalDateTime fecha,
        EstadoPedido estado,
        TipoPedido tipo,
        BigDecimal total

) {

    public static PedidoResponse desde(Pedido pedido) {

        return new PedidoResponse(
                pedido.getId(),
                pedido.getCliente().getId(),
                pedido.getRepartidor() != null
                        ? pedido.getRepartidor().getId()
                        : null,
                pedido.getFecha(),
                pedido.getEstado(),
                pedido.getTipo(),
                pedido.getTotal()
        );
    }
}