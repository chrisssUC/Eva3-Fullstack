package com.saborcasero.backend.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.saborcasero.backend.model.Producto;
import com.saborcasero.backend.repository.ProductoRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductoService {

    private final ProductoRepository productoRepository;

    // Listar todos los productos
    public List<Producto> listar() {
        return productoRepository.findAll();
    }

    // Buscar producto por ID
    public Producto buscarPorId(Long id) {
        return productoRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Producto no encontrado"));
    }

    // Crear producto
    @Transactional
    public Producto crear(Producto producto) {

        if (productoRepository.existsByCodigo(producto.getCodigo())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "El código del producto ya existe");
        }

        producto.setId(null);
        return productoRepository.save(producto);
    }

    // Actualizar producto
    @Transactional
    public Producto actualizar(Long id, Producto datos) {

        Producto producto = buscarPorId(id);

        if (!producto.getCodigo().equals(datos.getCodigo())
                && productoRepository.existsByCodigo(datos.getCodigo())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "El código del producto ya existe");
        }

        producto.setCodigo(datos.getCodigo());
        producto.setNombre(datos.getNombre());
        producto.setCategoria(datos.getCategoria());
        producto.setPrecio(datos.getPrecio());
        producto.setStock(datos.getStock());
        producto.setTiempoPreparacion(datos.getTiempoPreparacion());

        return productoRepository.save(producto);
    }

    // Eliminar producto
    @Transactional
    public void eliminar(Long id) {
        Producto producto = buscarPorId(id);
        productoRepository.delete(producto);
    }
}