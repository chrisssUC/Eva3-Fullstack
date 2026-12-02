package com.saborcasero.backend.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.saborcasero.backend.dto.CrearDevolucionRequest;
import com.saborcasero.backend.dto.DevolucionResponse;
import com.saborcasero.backend.dto.ReporteVentasResponse;
import com.saborcasero.backend.service.VentasService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/pedidos")
@RequiredArgsConstructor
public class VentasController {

    private final VentasService ventasService;

    @GetMapping("/reportes")
    public ReporteVentasResponse reporte(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @AuthenticationPrincipal Jwt jwt) {
        return ventasService.reporte(desde, hasta, Long.valueOf(jwt.getSubject()));
    }

    @GetMapping("/{pedidoId}/devoluciones")
    public List<DevolucionResponse> devolucionesDePedido(
            @PathVariable Long pedidoId,
            @AuthenticationPrincipal Jwt jwt) {
        return ventasService.devolucionesDePedido(pedidoId, Long.valueOf(jwt.getSubject()));
    }

    @PostMapping("/{pedidoId}/devoluciones")
    public ResponseEntity<DevolucionResponse> devolver(
            @PathVariable Long pedidoId,
            @Valid @RequestBody CrearDevolucionRequest solicitud,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ventasService.devolver(pedidoId, solicitud, Long.valueOf(jwt.getSubject())));
    }
}
