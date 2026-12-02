package com.saborcasero.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.saborcasero.backend.model.Devolucion;

public record DevolucionResponse(

        Long id,
        Long pedidoId,
        Long detallePedidoId,
        Long productoId,
        String nombreProducto,
        Long registradoPorId,
        LocalDateTime fecha,
        Integer cantidad,
        BigDecimal precioUnitario,
        BigDecimal monto,
        String motivo

) {
    public static DevolucionResponse desde(Devolucion devolucion) {
        return new DevolucionResponse(
                devolucion.getId(),
                devolucion.getPedido().getId(),
                devolucion.getDetallePedido().getId(),
                devolucion.getDetallePedido().getProducto().getId(),
                devolucion.getDetallePedido().getProducto().getNombre(),
                devolucion.getRegistradoPor().getId(),
                devolucion.getFecha(),
                devolucion.getCantidad(),
                devolucion.getPrecioUnitario(),
                devolucion.getMonto(),
                devolucion.getMotivo());
    }
}
