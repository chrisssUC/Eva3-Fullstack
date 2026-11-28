package com.saborcasero.backend.controller;

import com.saborcasero.backend.dto.DetallePedidoResponse;
import com.saborcasero.backend.service.DetallePedidoService;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/pedidos/{pedidoId}/detalles")
@RequiredArgsConstructor
public class DetallePedidoController {

    private final DetallePedidoService detallePedidoService;

    @GetMapping
    public List<DetallePedidoResponse> listarDetalles(
            @PathVariable Long pedidoId) {

        return detallePedidoService.buscarPorPedido(pedidoId);
    }
}