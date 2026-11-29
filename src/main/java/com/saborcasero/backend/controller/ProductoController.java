package com.saborcasero.backend.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.saborcasero.backend.dto.ProductoRequest;
import com.saborcasero.backend.model.Producto;
import com.saborcasero.backend.service.ProductoService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/productos")
@RequiredArgsConstructor
public class ProductoController {

    private final ProductoService productoService;

    // GET: Listar productos
    @GetMapping
    public List<Producto> listar() {
        return productoService.listar();
    }

    // GET: Buscar producto por ID
    @GetMapping("/{id}")
    public Producto buscarPorId(@PathVariable Long id) {
        return productoService.buscarPorId(id);
    }

    // POST: Crear producto
    @PostMapping
    public ResponseEntity<Producto> crear(
            @Valid @RequestBody ProductoRequest solicitud) {

        Producto producto = productoService.crear(
                convertir(solicitud));

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(producto);
    }

    // PUT: Actualizar producto
    @PutMapping("/{id}")
    public Producto actualizar(
            @PathVariable Long id,
            @Valid @RequestBody ProductoRequest solicitud) {

        return productoService.actualizar(
                id, convertir(solicitud));
    }

    // DELETE: Eliminar producto
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(
            @PathVariable Long id) {

        productoService.eliminar(id);

        return ResponseEntity.noContent().build();
    }

    // Convertir DTO a entidad
    private Producto convertir(ProductoRequest solicitud) {

        Producto producto = new Producto();

        producto.setCodigo(solicitud.codigo());
        producto.setNombre(solicitud.nombre());
        producto.setCategoria(solicitud.categoria());
        producto.setPrecio(solicitud.precio());
        producto.setStock(solicitud.stock());
        producto.setTiempoPreparacion(
                solicitud.tiempoPreparacion());

        return producto;
    }
}