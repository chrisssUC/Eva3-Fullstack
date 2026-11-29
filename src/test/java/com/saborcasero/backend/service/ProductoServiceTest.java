package com.saborcasero.backend.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.saborcasero.backend.model.Producto;
import com.saborcasero.backend.repository.ProductoRepository;

class ProductoServiceTest {

    private final ProductoRepository repository = mock(ProductoRepository.class);
    private final ProductoService service = new ProductoService(repository);
    private Producto producto;

    @BeforeEach
    void prepararProducto() {
        producto = new Producto();
        producto.setId(1L);
        producto.setCodigo("P-01");
    }

    @Test
    void listaLosProductosDelRepositorio() {
        when(repository.findAll()).thenReturn(List.of(producto));

        assertEquals(List.of(producto), service.listar());
    }

    @Test
    void devuelveElProductoEncontrado() {
        when(repository.findById(1L)).thenReturn(Optional.of(producto));

        assertSame(producto, service.buscarPorId(1L));
    }

    @Test
    void rechazaLaBusquedaDeUnProductoInexistente() {
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ResponseStatusException.class, () -> service.buscarPorId(1L)).getStatusCode());
    }

    @Test
    void creaElProductoSinReutilizarElIdRecibido() {
        when(repository.save(producto)).thenReturn(producto);

        assertSame(producto, service.crear(producto));
        assertNull(producto.getId());
        verify(repository).save(producto);
    }

    @Test
    void rechazaCrearUnProductoConCodigoDuplicado() {
        when(repository.existsByCodigo("P-01")).thenReturn(true);

        assertEquals(HttpStatus.CONFLICT,
                assertThrows(ResponseStatusException.class, () -> service.crear(producto)).getStatusCode());
        verify(repository, never()).save(any());
    }

    @Test
    void actualizaLosDatosConservandoElCodigoYElId() {
        Producto datos = new Producto();
        datos.setCodigo("P-01");
        datos.setNombre("Empanada");
        datos.setCategoria("Entradas");
        datos.setPrecio(new BigDecimal("2500.00"));
        datos.setStock(10);
        datos.setTiempoPreparacion(15);
        when(repository.findById(1L)).thenReturn(Optional.of(producto));
        when(repository.save(producto)).thenReturn(producto);

        Producto actualizado = service.actualizar(1L, datos);

        assertEquals(1L, actualizado.getId());
        assertEquals("P-01", actualizado.getCodigo());
        assertEquals(datos.getNombre(), actualizado.getNombre());
        assertEquals(datos.getCategoria(), actualizado.getCategoria());
        assertEquals(datos.getPrecio(), actualizado.getPrecio());
        assertEquals(datos.getStock(), actualizado.getStock());
        assertEquals(datos.getTiempoPreparacion(), actualizado.getTiempoPreparacion());
        verify(repository, never()).existsByCodigo(anyString());
        verify(repository).save(producto);
    }

    @Test
    void rechazaCambiarElCodigoPorUnoDuplicado() {
        Producto datos = new Producto();
        datos.setCodigo("P-02");
        when(repository.findById(1L)).thenReturn(Optional.of(producto));
        when(repository.existsByCodigo("P-02")).thenReturn(true);

        assertEquals(HttpStatus.CONFLICT,
                assertThrows(ResponseStatusException.class, () -> service.actualizar(1L, datos)).getStatusCode());
        assertEquals("P-01", producto.getCodigo());
        verify(repository, never()).save(any());
    }

    @Test
    void eliminaElProductoEncontrado() {
        when(repository.findById(1L)).thenReturn(Optional.of(producto));

        service.eliminar(1L);

        verify(repository).delete(producto);
    }
}
