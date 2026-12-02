package com.saborcasero.backend.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.saborcasero.backend.dto.DetallePedidoResponse;
import com.saborcasero.backend.repository.DevolucionRepository;
import com.saborcasero.backend.repository.DetallePedidoRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DetallePedidoService {

    private final DetallePedidoRepository detallePedidoRepository;
    private final DevolucionRepository devolucionRepository;
    private final PedidoService pedidoService;

    // Consultar los detalles de un pedido
    public List<DetallePedidoResponse> buscarPorPedido(Long pedidoId, Long usuarioId) {
        pedidoService.buscarPedidoConsultable(pedidoId, usuarioId);

        return detallePedidoRepository.findByPedidoId(pedidoId)
                .stream()
                .map(detalle -> {
                    long devuelta = devolucionRepository.sumarCantidadDevuelta(detalle.getId());
                    return new DetallePedidoResponse(
                            detalle.getId(),
                            detalle.getProducto().getId(),
                            detalle.getProducto().getNombre(),
                            detalle.getCantidad(),
                            detalle.getPrecioUnitario(),
                            detalle.getPrecioUnitario().multiply(
                                    BigDecimal.valueOf(detalle.getCantidad())),
                            devuelta,
                            detalle.getCantidad() - devuelta);
                })
                .toList();
    }
}
