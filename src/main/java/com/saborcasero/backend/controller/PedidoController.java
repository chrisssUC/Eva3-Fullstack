package com.saborcasero.backend.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.saborcasero.backend.dto.CrearPedidoRequest;
import com.saborcasero.backend.dto.PedidoResponse;
import com.saborcasero.backend.model.EstadoPedido;
import com.saborcasero.backend.service.PedidoService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/pedidos")
@RequiredArgsConstructor
public class PedidoController {

    private final PedidoService pedidoService;

    // Listar pedidos
    @GetMapping
    public List<PedidoResponse> listar(
            @AuthenticationPrincipal Jwt jwt) {

        Long usuarioId = Long.valueOf(jwt.getSubject());

        return pedidoService.listarRespuesta(usuarioId);
    }

    // Buscar pedido por ID
    @GetMapping("/{id}")
    public PedidoResponse buscarPorId(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt) {

        Long usuarioId = Long.valueOf(jwt.getSubject());

        return pedidoService.buscarRespuesta(
                id, usuarioId);
    }

    // Crear pedido
    @PostMapping
    public ResponseEntity<PedidoResponse> crear(
            @Valid @RequestBody CrearPedidoRequest solicitud,
            @AuthenticationPrincipal Jwt jwt) {

        Long usuarioId = Long.valueOf(jwt.getSubject());

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(pedidoService.crearRespuesta(
                        solicitud, usuarioId));
    }

    // Cambiar estado del pedido
    @PatchMapping("/{id}/estado")
    public PedidoResponse cambiarEstado(
            @PathVariable Long id,
            @Valid @RequestBody EstadoRequest solicitud,
            @AuthenticationPrincipal Jwt jwt) {

        Long usuarioId = Long.valueOf(jwt.getSubject());

        return pedidoService.cambiarEstadoRespuesta(
                id,
                solicitud.estado(),
                usuarioId);
    }

    // Asignar repartidor
    @PatchMapping("/{id}/repartidor")
    public PedidoResponse asignarRepartidor(
            @PathVariable Long id,
            @Valid @RequestBody RepartidorRequest solicitud,
            @AuthenticationPrincipal Jwt jwt) {

        Long usuarioId = Long.valueOf(jwt.getSubject());

        return pedidoService.asignarRepartidorRespuesta(
                id,
                solicitud.repartidorId(),
                usuarioId);
    }

    // DTO para cambiar estado
    public record EstadoRequest(
            @NotNull EstadoPedido estado
    ) {}

    // DTO para asignar repartidor
    public record RepartidorRequest(
            @NotNull @Positive Long repartidorId
    ) {}
}