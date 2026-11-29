package com.saborcasero.backend.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.server.ResponseStatusException;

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

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;

@Service
@Validated
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PedidoService {

    private final PedidoRepository pedidoRepository;
    private final ProductoRepository productoRepository;
    private final UsuarioRepository usuarioRepository;
    private final DetallePedidoRepository detallePedidoRepository;

    // Listar pedidos
    public List<Pedido> listar() {
        return pedidoRepository.findAll();
    }

    // Buscar pedido por ID
    public Pedido buscarPorId(Long id) {
        return pedidoRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Pedido no encontrado"));
    }

    // Buscar pedidos por cliente
    public List<Pedido> buscarPorCliente(Long clienteId) {
        return pedidoRepository.findByClienteId(clienteId);
    }

    // Buscar pedidos por estado
    public List<Pedido> buscarPorEstado(EstadoPedido estado) {
        return pedidoRepository.findByEstado(estado);
    }

    // Buscar pedidos por repartidor
    public List<Pedido> buscarPorRepartidor(Long repartidorId) {
        return pedidoRepository.findByRepartidorId(repartidorId);
    }

    // Obtener usuario autenticado
    private Usuario usuarioAutenticado(Long usuarioId) {

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Usuario no encontrado"));

        if (!usuario.isActivo()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Usuario desactivado");
        }

        return usuario;
    }

    // Error de permisos
    private ResponseStatusException accesoDenegado() {
        return new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "No tienes permisos para esta operacion");
    }

    // Comprobar repartidor asignado
    private boolean repartidorAsignado(
            Usuario usuario, Pedido pedido) {

        return pedido.getRepartidor() != null
                && Objects.equals(
                        pedido.getRepartidor().getId(),
                        usuario.getId());
    }

    // Comprobar permisos de consulta
    private boolean puedeConsultar(
            Usuario usuario, Pedido pedido) {

        return switch (usuario.getRol()) {

            case CLIENTE ->
                    Objects.equals(
                            pedido.getCliente().getId(),
                            usuario.getId());

            case MESERO ->
                    pedido.getTipo() == TipoPedido.SALA;

            case REPARTIDOR ->
                    repartidorAsignado(usuario, pedido);

            case COCINERO, JEFE_COCINA, ADMINISTRADOR, VENDEDOR ->
                    true;
        };
    }

    // Crear un nuevo pedido
    @Transactional
    public Pedido crear(
            @NotNull @Valid CrearPedidoRequest solicitud) {

        Usuario cliente = usuarioRepository
                .findById(solicitud.clienteId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Cliente no encontrado"));

        if (cliente.getRol() != Rol.CLIENTE
                || !cliente.isActivo()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El cliente no es valido");
        }

        if (solicitud.tipo() == TipoPedido.DELIVERY
                && (solicitud.direccion() == null
                || solicitud.direccion().isBlank())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El delivery requiere una direccion");
        }

        Pedido pedido = new Pedido();

        pedido.setCliente(cliente);
        pedido.setTipo(solicitud.tipo());
        pedido.setEstado(EstadoPedido.RECIBIDO);
        pedido.setDireccion(solicitud.direccion());
        pedido.setObservaciones(solicitud.observaciones());

        BigDecimal total = BigDecimal.ZERO;

        List<DetallePedido> detalles = new ArrayList<>();
        Map<Long, Integer> cantidades = new TreeMap<>();

        // Validar productos repetidos
        for (CrearPedidoRequest.Item item
                : solicitud.productos()) {

            if (cantidades.putIfAbsent(
                    item.productoId(),
                    item.cantidad()) != null) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Producto repetido en el pedido");
            }
        }

        // Procesar productos y descontar stock
        for (var item : cantidades.entrySet()) {

            Producto producto = productoRepository
                    .buscarParaActualizar(item.getKey())
                    .orElseThrow(() ->
                            new ResponseStatusException(
                                    HttpStatus.NOT_FOUND,
                                    "Producto no encontrado"));

            int cantidad = item.getValue();

            if (producto.getStock() < cantidad) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Stock insuficiente: "
                                + producto.getNombre());
            }

            BigDecimal subtotal = producto.getPrecio()
                    .multiply(BigDecimal.valueOf(cantidad));

            total = total.add(subtotal);

            producto.setStock(
                    producto.getStock() - cantidad);

            productoRepository.save(producto);

            DetallePedido detalle = new DetallePedido();

            detalle.setPedido(pedido);
            detalle.setProducto(producto);
            detalle.setCantidad(cantidad);
            detalle.setPrecioUnitario(producto.getPrecio());

            detalles.add(detalle);
        }

        pedido.setTotal(total);

        pedidoRepository.save(pedido);
        detallePedidoRepository.saveAll(detalles);

        return pedido;
    }

    // Cambiar estado del pedido
    @Transactional
    public Pedido cambiarEstado(
            Long id,
            @NotNull EstadoPedido nuevoEstado) {

        Pedido pedido = pedidoRepository
                .buscarParaActualizar(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Pedido no encontrado"));

        return aplicarCambioEstado(pedido, nuevoEstado);
    }

    // Validar transiciones de estado
    private Pedido aplicarCambioEstado(
            Pedido pedido,
            EstadoPedido nuevoEstado) {

        boolean cambioValido = switch (pedido.getEstado()) {

            case RECIBIDO ->
                    nuevoEstado == EstadoPedido.EN_PREPARACION;

            case EN_PREPARACION ->
                    nuevoEstado == EstadoPedido.LISTO_PARA_ENTREGAR;

            case LISTO_PARA_ENTREGAR ->
                    pedido.getTipo() == TipoPedido.SALA
                            ? nuevoEstado == EstadoPedido.ENTREGADO
                            : nuevoEstado == EstadoPedido.EN_CAMINO
                              && pedido.getRepartidor() != null;

            case EN_CAMINO ->
                    nuevoEstado == EstadoPedido.ENTREGADO;

            case ENTREGADO -> false;
        };

        if (!cambioValido) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cambio de estado no permitido");
        }

        pedido.setEstado(nuevoEstado);

        return pedidoRepository.save(pedido);
    }

    // Asignar repartidor
    @Transactional
    public Pedido asignarRepartidor(
            Long pedidoId,
            Long repartidorId) {

        Pedido pedido = pedidoRepository
                .buscarParaActualizar(pedidoId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Pedido no encontrado"));

        if (pedido.getTipo() != TipoPedido.DELIVERY) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El pedido no es delivery");
        }

        if (pedido.getEstado()
                != EstadoPedido.LISTO_PARA_ENTREGAR) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "El pedido no esta listo o ya fue despachado");
        }

        Usuario repartidor = usuarioRepository
                .findById(repartidorId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Repartidor no encontrado"));

        if (repartidor.getRol() != Rol.REPARTIDOR
                || !repartidor.isActivo()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El usuario no es un repartidor activo");
        }

        pedido.setRepartidor(repartidor);

        return pedidoRepository.save(pedido);
    }

    // Listar pedidos segun el rol del usuario
    public List<PedidoResponse> listarRespuesta(Long usuarioId) {

        Usuario usuario = usuarioAutenticado(usuarioId);

        List<Pedido> pedidos = switch (usuario.getRol()) {

            case CLIENTE ->
                    buscarPorCliente(usuario.getId());

            case REPARTIDOR ->
                    buscarPorRepartidor(usuario.getId());

            default -> listar();
        };

        return pedidos.stream()
                .filter(pedido ->
                        puedeConsultar(usuario, pedido))
                .map(PedidoResponse::desde)
                .toList();
    }

    // Buscar pedido con validacion de permisos
    public PedidoResponse buscarRespuesta(
            Long id,
            Long usuarioId) {
        return PedidoResponse.desde(buscarPedidoConsultable(id, usuarioId));
    }

    Pedido buscarPedidoConsultable(Long id, Long usuarioId) {
        Usuario usuario = usuarioAutenticado(usuarioId);
        Pedido pedido = buscarPorId(id);

        if (!puedeConsultar(usuario, pedido)) {
            throw accesoDenegado();
        }

        return pedido;
    }

    // Crear pedido con validacion de permisos
    @Transactional
    public PedidoResponse crearRespuesta(
            @NotNull @Valid CrearPedidoRequest solicitud,
            Long usuarioId) {

        Usuario usuario = usuarioAutenticado(usuarioId);

        boolean permitido = switch (usuario.getRol()) {

            case CLIENTE ->
                    Objects.equals(
                            solicitud.clienteId(),
                            usuario.getId());

            case MESERO ->
                    solicitud.tipo() == TipoPedido.SALA;

            case ADMINISTRADOR -> true;

            default -> false;
        };

        if (!permitido) {
            throw accesoDenegado();
        }

        return PedidoResponse.desde(crear(solicitud));
    }

    // Cambiar estado segun los permisos del usuario
    @Transactional
    public PedidoResponse cambiarEstadoRespuesta(
            Long id,
            @NotNull EstadoPedido estado,
            Long usuarioId) {

        Usuario usuario = usuarioAutenticado(usuarioId);

        Pedido pedido = pedidoRepository
                .buscarParaActualizar(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Pedido no encontrado"));

        boolean permitido = switch (usuario.getRol()) {

            case ADMINISTRADOR -> true;

            case COCINERO, JEFE_COCINA ->
                    estado == EstadoPedido.EN_PREPARACION
                    || estado == EstadoPedido.LISTO_PARA_ENTREGAR;

            case MESERO ->
                    pedido.getTipo() == TipoPedido.SALA
                    && estado == EstadoPedido.ENTREGADO;

            case REPARTIDOR ->
                    pedido.getTipo() == TipoPedido.DELIVERY
                    && repartidorAsignado(usuario, pedido)
                    && (estado == EstadoPedido.EN_CAMINO
                    || estado == EstadoPedido.ENTREGADO);

            default -> false;
        };

        if (!permitido) {
            throw accesoDenegado();
        }

        return PedidoResponse.desde(
                aplicarCambioEstado(pedido, estado));
    }

    // Asignar repartidor con validacion de permisos
    @Transactional
    public PedidoResponse asignarRepartidorRespuesta(
            Long id,
            Long repartidorId,
            Long usuarioId) {

        Usuario usuario = usuarioAutenticado(usuarioId);

        if (usuario.getRol() != Rol.JEFE_COCINA
                && usuario.getRol() != Rol.ADMINISTRADOR) {

            throw accesoDenegado();
        }

        return PedidoResponse.desde(
                asignarRepartidor(id, repartidorId));
    }
}
