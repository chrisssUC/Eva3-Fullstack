package com.saborcasero.backend.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.saborcasero.backend.dto.DetallePedidoResponse;
import com.saborcasero.backend.repository.DetallePedidoRepository;
import com.saborcasero.backend.repository.PedidoRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DetallePedidoService {

    private final DetallePedidoRepository detallePedidoRepository;
    private final PedidoRepository pedidoRepository;

    // Consultar los detalles de un pedido
    public List<DetallePedidoResponse> buscarPorPedido(Long pedidoId) {

        if (!pedidoRepository.existsById(pedidoId)) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Pedido no encontrado");
        }

        return detallePedidoRepository.findByPedidoId(pedidoId)
                .stream()
                .map(detalle -> new DetallePedidoResponse(
                        detalle.getId(),
                        detalle.getProducto().getId(),
                        detalle.getProducto().getNombre(),
                        detalle.getCantidad(),
                        detalle.getPrecioUnitario(),
                        detalle.getPrecioUnitario().multiply(
                                BigDecimal.valueOf(detalle.getCantidad()))
                ))
                .toList();
    }
}