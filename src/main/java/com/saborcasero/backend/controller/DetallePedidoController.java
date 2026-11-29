package com.saborcasero.backend.controller;

import com.saborcasero.backend.dto.DetallePedidoResponse;
import com.saborcasero.backend.service.DetallePedidoService;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/pedidos/{pedidoId}/detalles")
@RequiredArgsConstructor
public class DetallePedidoController {

    private final DetallePedidoService detallePedidoService;

    @GetMapping
    public List<DetallePedidoResponse> listarDetalles(
            @PathVariable Long pedidoId,
            @AuthenticationPrincipal Jwt jwt) {

        return detallePedidoService.buscarPorPedido(pedidoId, Long.valueOf(jwt.getSubject()));
    }
}
