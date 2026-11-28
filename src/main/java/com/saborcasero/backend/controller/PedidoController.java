package com.saborcasero.backend.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
@RequestMapping("/api/pedidos")
@RequiredArgsConstructor
public class PedidoController {

    private final PedidoService pedidoService;

    // Listar pedidos
    @GetMapping
    public List<PedidoResponse> listar() {
        return pedidoService.listarRespuesta();
    }

    // Buscar pedido por ID
    @GetMapping("/{id}")
    public PedidoResponse buscarPorId(
            @PathVariable Long id) {

        return pedidoService.buscarRespuesta(id);
    }

    // Crear pedido
    @PostMapping
    public ResponseEntity<PedidoResponse> crear(
            @Valid @RequestBody CrearPedidoRequest solicitud) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(pedidoService.crearRespuesta(solicitud));
    }

    // Cambiar estado
    @PatchMapping("/{id}/estado")
    public PedidoResponse cambiarEstado(
            @PathVariable Long id,
            @Valid @RequestBody EstadoRequest solicitud) {

        return pedidoService.cambiarEstadoRespuesta(
                id, solicitud.estado());
    }

    // Asignar repartidor
    @PatchMapping("/{id}/repartidor")
    public PedidoResponse asignarRepartidor(
            @PathVariable Long id,
            @Valid @RequestBody RepartidorRequest solicitud) {

        return pedidoService.asignarRepartidorRespuesta(
                id, solicitud.repartidorId());
    }

    public record EstadoRequest(
            @NotNull EstadoPedido estado
    ) {}

    public record RepartidorRequest(
            @NotNull @Positive Long repartidorId
    ) {}
}