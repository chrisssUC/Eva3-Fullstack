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

import static com.saborcasero.backend.model.EstadoPedido.*;

import com.saborcasero.backend.dto.CrearPedidoRequest;
import com.saborcasero.backend.dto.PedidoResponse;
import com.saborcasero.backend.model.DetallePedido;
import com.saborcasero.backend.model.EstadoPedido;
import com.saborcasero.backend.model.Pedido;
import com.saborcasero.backend.model.Producto;
import com.saborcasero.backend.model.Rol;
import com.saborcasero.backend.model.TipoPedido;
import com.saborcasero.backend.model.Usuario;
import com.saborcasero.backend.repository.DetallePedidoRepository;
import com.saborcasero.backend.repository.PedidoRepository;
import com.saborcasero.backend.repository.ProductoRepository;
import com.saborcasero.backend.repository.UsuarioRepository;
import org.mockito.ArgumentCaptor;

class PedidoServiceTest {

    private final PedidoRepository pedidos = mock(PedidoRepository.class);
    private final ProductoRepository productos = mock(ProductoRepository.class);
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final DetallePedidoRepository detalles = mock(DetallePedidoRepository.class);
    private final PedidoService service = new PedidoService(pedidos, productos, usuarios, detalles);

    private Usuario cliente;
    private Producto producto;

    @BeforeEach
    void prepararDatos() {
        cliente = usuario(1L, Rol.CLIENTE);
        producto = new Producto();
        producto.setId(11L);
        producto.setPrecio(new BigDecimal("2500.00"));
        producto.setStock(5);
    }

    @Test
    void creaPedidoConTotalDetallesYDescuentoDeStock() {
        when(productos.buscarParaActualizar(11L)).thenReturn(Optional.of(producto));
        Producto segundo = new Producto();
        segundo.setId(12L);
        segundo.setPrecio(new BigDecimal("1000.00"));
        segundo.setStock(4);
        when(productos.buscarParaActualizar(12L)).thenReturn(Optional.of(segundo));

        PedidoResponse respuesta = service.crearRespuesta(
                solicitud(TipoPedido.DELIVERY, "Av. Central 123",
                        new CrearPedidoRequest.Item(11L, 2), new CrearPedidoRequest.Item(12L, 1)),
                cliente.getId());

        assertEquals(RECIBIDO, respuesta.estado());
        assertEquals(cliente.getId(), respuesta.clienteId());
        assertEquals(new BigDecimal("6000.00"), respuesta.total());
        assertEquals(3, producto.getStock());
        assertEquals(3, segundo.getStock());
        verify(productos).save(producto);
        verify(productos).save(segundo);
        ArgumentCaptor<Pedido> captor = ArgumentCaptor.forClass(Pedido.class);
        verify(pedidos).save(captor.capture());
        Pedido guardado = captor.getValue();
        assertEquals("Av. Central 123", guardado.getDireccion());
        ArgumentCaptor<Iterable<DetallePedido>> lineas = ArgumentCaptor.captor();
        verify(detalles).saveAll(lineas.capture());
        var iterator = lineas.getValue().iterator();
        DetallePedido primera = iterator.next();
        DetallePedido segunda = iterator.next();
        assertFalse(iterator.hasNext());
        assertSame(guardado, primera.getPedido());
        assertSame(guardado, segunda.getPedido());
        assertSame(producto, primera.getProducto());
        assertSame(segundo, segunda.getProducto());
        assertEquals(2, primera.getCantidad());
        assertEquals(1, segunda.getCantidad());
        assertEquals(new BigDecimal("2500.00"), primera.getPrecioUnitario());
        assertEquals(new BigDecimal("1000.00"), segunda.getPrecioUnitario());
    }

    @Test
    void rechazaCrearUnPedidoParaUnClienteInactivo() {
        cliente.setActivo(false);

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service.crear(solicitud(TipoPedido.SALA, null))).getStatusCode());
        verifyNoInteractions(productos, pedidos, detalles);
    }

    @Test
    void rechazaUnDeliverySinDireccion() {
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service.crear(solicitud(TipoPedido.DELIVERY, " "))).getStatusCode());
        verifyNoInteractions(productos, pedidos, detalles);
    }

    @Test
    void rechazaProductosRepetidosAntesDeConsultarElStock() {
        CrearPedidoRequest.Item item = new CrearPedidoRequest.Item(11L, 1);

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service.crear(solicitud(TipoPedido.SALA, null, item, item))).getStatusCode());
        verifyNoInteractions(productos, pedidos, detalles);
    }

    @Test
    void rechazaStockInsuficienteSinGuardarElPedido() {
        when(productos.buscarParaActualizar(11L)).thenReturn(Optional.of(producto));

        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> service.crear(solicitud(TipoPedido.SALA, null,
                        new CrearPedidoRequest.Item(11L, 6)))).getStatusCode());
        assertEquals(5, producto.getStock());
        verify(productos, never()).save(any());
        verifyNoInteractions(pedidos, detalles);
    }

    @Test
    void listaSoloLosPedidosDelCliente() {
        Pedido propio = pedido(TipoPedido.SALA, RECIBIDO);
        when(pedidos.findByClienteId(cliente.getId())).thenReturn(List.of(propio));

        assertEquals(List.of(PedidoResponse.desde(propio)), service.listarRespuesta(cliente.getId()));
        verify(pedidos, never()).findAll();
    }

    @Test
    void deniegaConsultarUnPedidoDeOtroCliente() {
        Usuario otroCliente = usuario(2L, Rol.CLIENTE);
        Pedido pedido = pedido(TipoPedido.SALA, RECIBIDO);
        when(pedidos.findById(pedido.getId())).thenReturn(Optional.of(pedido));

        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> service.buscarRespuesta(pedido.getId(), otroCliente.getId())).getStatusCode());
    }

    @Test
    void permiteACocinaIniciarLaPreparacion() {
        Usuario cocinero = usuario(2L, Rol.COCINERO);
        Pedido pedido = pedido(TipoPedido.SALA, RECIBIDO);
        when(pedidos.buscarParaActualizar(pedido.getId())).thenReturn(Optional.of(pedido));
        when(pedidos.save(pedido)).thenReturn(pedido);

        assertEquals(EN_PREPARACION,
                service.cambiarEstadoRespuesta(pedido.getId(), EN_PREPARACION, cocinero.getId()).estado());
        verify(pedidos).save(pedido);
    }

    @Test
    void rechazaSaltarUnEstadoAunqueElUsuarioTengaPermiso() {
        Usuario administrador = usuario(2L, Rol.ADMINISTRADOR);
        Pedido pedido = pedido(TipoPedido.SALA, RECIBIDO);
        when(pedidos.buscarParaActualizar(pedido.getId())).thenReturn(Optional.of(pedido));

        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> service.cambiarEstadoRespuesta(pedido.getId(), ENTREGADO, administrador.getId())).getStatusCode());
        assertEquals(RECIBIDO, pedido.getEstado());
        verify(pedidos, never()).save(any());
    }

    @Test
    void deniegaElCambioDeEstadoAUnRepartidorSinAsignacion() {
        Usuario repartidor = usuario(2L, Rol.REPARTIDOR);
        Pedido pedido = pedido(TipoPedido.DELIVERY, LISTO_PARA_ENTREGAR);
        when(pedidos.buscarParaActualizar(pedido.getId())).thenReturn(Optional.of(pedido));

        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> service.cambiarEstadoRespuesta(pedido.getId(), EN_CAMINO, repartidor.getId())).getStatusCode());
        verify(pedidos, never()).save(any());
    }

    @Test
    void permiteAJefaturaAsignarUnRepartidorActivoAUnDeliveryListo() {
        Usuario jefe = usuario(2L, Rol.JEFE_COCINA);
        Usuario repartidor = usuario(3L, Rol.REPARTIDOR);
        Pedido pedido = pedido(TipoPedido.DELIVERY, LISTO_PARA_ENTREGAR);
        when(pedidos.buscarParaActualizar(pedido.getId())).thenReturn(Optional.of(pedido));
        when(pedidos.save(pedido)).thenReturn(pedido);

        PedidoResponse respuesta = service.asignarRepartidorRespuesta(pedido.getId(), repartidor.getId(), jefe.getId());

        assertEquals(repartidor.getId(), respuesta.repartidorId());
        assertSame(repartidor, pedido.getRepartidor());
        verify(pedidos).save(pedido);
    }

    @Test
    void rechazaAsignarUnRepartidorInactivo() {
        Usuario jefe = usuario(2L, Rol.JEFE_COCINA);
        Usuario repartidor = usuario(3L, Rol.REPARTIDOR);
        repartidor.setActivo(false);
        Pedido pedido = pedido(TipoPedido.DELIVERY, LISTO_PARA_ENTREGAR);
        when(pedidos.buscarParaActualizar(pedido.getId())).thenReturn(Optional.of(pedido));

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> service.asignarRepartidorRespuesta(pedido.getId(), repartidor.getId(), jefe.getId())).getStatusCode());
        assertNull(pedido.getRepartidor());
        verify(pedidos, never()).save(any());
    }

    private Usuario usuario(long id, Rol rol) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setRol(rol);
        when(usuarios.findById(id)).thenReturn(Optional.of(usuario));
        return usuario;
    }

    private Pedido pedido(TipoPedido tipo, EstadoPedido estado) {
        Pedido pedido = new Pedido();
        pedido.setId(21L);
        pedido.setCliente(cliente);
        pedido.setTipo(tipo);
        pedido.setEstado(estado);
        return pedido;
    }

    private CrearPedidoRequest solicitud(TipoPedido tipo, String direccion, CrearPedidoRequest.Item... items) {
        List<CrearPedidoRequest.Item> lineas = items.length == 0
                ? List.of(new CrearPedidoRequest.Item(11L, 1))
                : List.of(items);
        return new CrearPedidoRequest(cliente.getId(), tipo, direccion, null, lineas);
    }
}
