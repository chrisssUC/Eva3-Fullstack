package com.saborcasero.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.saborcasero.backend.dto.CrearDevolucionRequest;
import com.saborcasero.backend.model.Devolucion;
import com.saborcasero.backend.model.DetallePedido;
import com.saborcasero.backend.model.EstadoPedido;
import com.saborcasero.backend.model.Pedido;
import com.saborcasero.backend.model.Producto;
import com.saborcasero.backend.model.Rol;
import com.saborcasero.backend.model.TipoPedido;
import com.saborcasero.backend.model.Usuario;
import com.saborcasero.backend.repository.DevolucionRepository;
import com.saborcasero.backend.repository.DetallePedidoRepository;
import com.saborcasero.backend.repository.PedidoRepository;
import com.saborcasero.backend.repository.ProductoRepository;
import com.saborcasero.backend.repository.UsuarioRepository;

class VentasServiceTest {

    private final PedidoRepository pedidos = org.mockito.Mockito.mock(PedidoRepository.class);
    private final DetallePedidoRepository detalles = org.mockito.Mockito.mock(DetallePedidoRepository.class);
    private final DevolucionRepository devoluciones = org.mockito.Mockito.mock(DevolucionRepository.class);
    private final ProductoRepository productos = org.mockito.Mockito.mock(ProductoRepository.class);
    private final UsuarioRepository usuarios = org.mockito.Mockito.mock(UsuarioRepository.class);
    private final VentasService service = new VentasService(pedidos, detalles, devoluciones, productos, usuarios);

    @Test
    void registraDevolucionParcialYReintegraStock() {
        Pedido pedido = pedido(42L, EstadoPedido.ENTREGADO, new BigDecimal("4000"));
        DetallePedido detalle = detalle(7L, pedido, 4, new BigDecimal("1000"));
        Producto producto = detalle.getProducto();
        producto.setStock(5);
        when(usuarios.findById(3L)).thenReturn(Optional.of(usuario(3L, Rol.ADMINISTRADOR)));
        when(pedidos.buscarParaActualizar(42L)).thenReturn(Optional.of(pedido));
        when(detalles.findById(7L)).thenReturn(Optional.of(detalle));
        when(devoluciones.sumarCantidadDevuelta(7L)).thenReturn(1L);
        when(productos.buscarParaActualizar(9L)).thenReturn(Optional.of(producto));
        when(productos.save(producto)).thenReturn(producto);
        when(devoluciones.save(any(Devolucion.class))).thenAnswer(invocacion -> {
            Devolucion guardada = invocacion.getArgument(0);
            guardada.setId(11L);
            return guardada;
        });

        var response = service.devolver(
                42L, new CrearDevolucionRequest(7L, 2, "Producto sin abrir"), 3L);

        assertEquals(11L, response.id());
        assertEquals(new BigDecimal("2000"), response.monto());
        assertEquals(7, producto.getStock());
        assertEquals("Producto sin abrir", response.motivo());
        verify(productos).save(producto);
    }

    @Test
    void rechazaDevolucionDePedidoNoEntregado() {
        when(usuarios.findById(3L)).thenReturn(Optional.of(usuario(3L, Rol.ADMINISTRADOR)));
        when(pedidos.buscarParaActualizar(42L))
                .thenReturn(Optional.of(pedido(42L, EstadoPedido.EN_PREPARACION, BigDecimal.TEN)));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.devolver(42L, new CrearDevolucionRequest(7L, 1, null), 3L));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(detalles, never()).findById(7L);
    }

    @Test
    void rechazaDevolverMasUnidadesQueLasAunDisponibles() {
        Pedido pedido = pedido(42L, EstadoPedido.ENTREGADO, new BigDecimal("4000"));
        when(usuarios.findById(3L)).thenReturn(Optional.of(usuario(3L, Rol.ADMINISTRADOR)));
        when(pedidos.buscarParaActualizar(42L)).thenReturn(Optional.of(pedido));
        when(detalles.findById(7L)).thenReturn(Optional.of(detalle(7L, pedido, 4, BigDecimal.ONE)));
        when(devoluciones.sumarCantidadDevuelta(7L)).thenReturn(3L);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.devolver(42L, new CrearDevolucionRequest(7L, 2, null), 3L));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(productos, never()).save(any(Producto.class));
        verify(devoluciones, never()).save(any(Devolucion.class));
    }

    @Test
    void rechazaLaDevolucionSiElDetallePerteneceAOtroPedido() {
        Pedido pedido = pedido(42L, EstadoPedido.ENTREGADO, BigDecimal.TEN);
        when(usuarios.findById(3L)).thenReturn(Optional.of(usuario(3L, Rol.ADMINISTRADOR)));
        when(pedidos.buscarParaActualizar(42L)).thenReturn(Optional.of(pedido));
        when(detalles.findById(7L)).thenReturn(Optional.of(
                detalle(7L, pedido(43L, EstadoPedido.ENTREGADO, BigDecimal.TEN), 2, BigDecimal.ONE)));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.devolver(42L, new CrearDevolucionRequest(7L, 1, null), 3L));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(productos, never()).buscarParaActualizar(9L);
    }

    @Test
    void calculaElReporteNetoRestandoDevolucionesDelPeriodo() {
        Pedido pedido = pedido(42L, EstadoPedido.ENTREGADO, new BigDecimal("4500"));
        Devolucion devolucion = devolucion(11L, pedido, detalle(7L, pedido, 2, new BigDecimal("1000")),
                usuario(3L, Rol.ADMINISTRADOR), 1, new BigDecimal("1000"));
        when(usuarios.findById(3L)).thenReturn(Optional.of(usuario(3L, Rol.ADMINISTRADOR)));
        when(pedidos.findByEstadoAndFechaGreaterThanEqualAndFechaLessThanOrderByFechaDesc(
                EstadoPedido.ENTREGADO, LocalDate.of(2026, 12, 1).atStartOfDay(),
                LocalDate.of(2027, 1, 1).atStartOfDay())).thenReturn(List.of(pedido));
        when(devoluciones.findByFechaGreaterThanEqualAndFechaLessThanOrderByFechaDesc(
                LocalDate.of(2026, 12, 1).atStartOfDay(),
                LocalDate.of(2027, 1, 1).atStartOfDay())).thenReturn(List.of(devolucion));

        var response = service.reporte(
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), 3L);

        assertEquals(1, response.cantidadVentas());
        assertEquals(new BigDecimal("4500"), response.totalVentas());
        assertEquals(new BigDecimal("1000"), response.totalDevoluciones());
        assertEquals(new BigDecimal("3500"), response.totalNeto());
    }

    @Test
    void rechazaRangoDeFechasInvertido() {
        when(usuarios.findById(3L)).thenReturn(Optional.of(usuario(3L, Rol.ADMINISTRADOR)));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.reporte(LocalDate.of(2026, 12, 31), LocalDate.of(2026, 12, 1), 3L));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
    }

    @Test
    void rechazaOperacionesDeUsuarioQueNoSeaAdministrador() {
        when(usuarios.findById(3L)).thenReturn(Optional.of(usuario(3L, Rol.VENDEDOR)));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.reporte(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), 3L));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
    }

    private Pedido pedido(Long id, EstadoPedido estado, BigDecimal total) {
        Pedido pedido = new Pedido();
        pedido.setId(id);
        pedido.setCliente(usuario(1L, Rol.CLIENTE));
        pedido.setEstado(estado);
        pedido.setTipo(TipoPedido.SALA);
        pedido.setFecha(LocalDateTime.of(2026, 12, 10, 12, 0));
        pedido.setTotal(total);
        return pedido;
    }

    private DetallePedido detalle(Long id, Pedido pedido, int cantidad, BigDecimal precio) {
        Producto producto = new Producto();
        producto.setId(9L);
        producto.setNombre("Pastel de choclo");
        DetallePedido detalle = new DetallePedido();
        detalle.setId(id);
        detalle.setPedido(pedido);
        detalle.setProducto(producto);
        detalle.setCantidad(cantidad);
        detalle.setPrecioUnitario(precio);
        return detalle;
    }

    private Devolucion devolucion(
            Long id, Pedido pedido, DetallePedido detalle, Usuario usuario, int cantidad, BigDecimal monto) {
        Devolucion devolucion = new Devolucion();
        devolucion.setId(id);
        devolucion.setPedido(pedido);
        devolucion.setDetallePedido(detalle);
        devolucion.setRegistradoPor(usuario);
        devolucion.setFecha(LocalDateTime.of(2026, 12, 15, 13, 30));
        devolucion.setCantidad(cantidad);
        devolucion.setPrecioUnitario(detalle.getPrecioUnitario());
        devolucion.setMonto(monto);
        return devolucion;
    }

    private Usuario usuario(Long id, Rol rol) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setRol(rol);
        usuario.setActivo(true);
        return usuario;
    }
}
