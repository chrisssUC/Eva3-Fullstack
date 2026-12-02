package com.saborcasero.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.saborcasero.backend.model.Pedido;
import com.saborcasero.backend.model.TipoPedido;

public record VentaReporteResponse(

        Long pedidoId,
        Long clienteId,
        LocalDateTime fecha,
        TipoPedido tipo,
        BigDecimal total

) {
    public static VentaReporteResponse desde(Pedido pedido) {
        return new VentaReporteResponse(
                pedido.getId(),
                pedido.getCliente().getId(),
                pedido.getFecha(),
                pedido.getTipo(),
                pedido.getTotal());
    }
}
