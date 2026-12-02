package com.saborcasero.backend.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.saborcasero.backend.dto.CrearDevolucionRequest;
import com.saborcasero.backend.dto.DevolucionResponse;
import com.saborcasero.backend.dto.ReporteVentasResponse;
import com.saborcasero.backend.dto.VentaReporteResponse;
import com.saborcasero.backend.model.Devolucion;
import com.saborcasero.backend.model.DetallePedido;
import com.saborcasero.backend.model.EstadoPedido;
import com.saborcasero.backend.model.Pedido;
import com.saborcasero.backend.model.Producto;
import com.saborcasero.backend.model.Rol;
import com.saborcasero.backend.model.Usuario;
import com.saborcasero.backend.repository.DevolucionRepository;
import com.saborcasero.backend.repository.DetallePedidoRepository;
import com.saborcasero.backend.repository.PedidoRepository;
import com.saborcasero.backend.repository.ProductoRepository;
import com.saborcasero.backend.repository.UsuarioRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VentasService {

    private final PedidoRepository pedidoRepository;
    private final DetallePedidoRepository detallePedidoRepository;
    private final DevolucionRepository devolucionRepository;
    private final ProductoRepository productoRepository;
    private final UsuarioRepository usuarioRepository;

    @Transactional
    public DevolucionResponse devolver(
            Long pedidoId,
            CrearDevolucionRequest solicitud,
            Long usuarioId) {
        Usuario usuario = administradorActivo(usuarioId);
        Pedido pedido = pedidoRepository.buscarParaActualizar(pedidoId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Pedido no encontrado"));
        if (pedido.getEstado() != EstadoPedido.ENTREGADO) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Solo se pueden devolver productos de pedidos entregados");
        }

        DetallePedido detalle = detallePedidoRepository.findById(solicitud.detallePedidoId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "El producto no pertenece a un pedido disponible"));
        if (!pedidoId.equals(detalle.getPedido().getId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El producto no pertenece al pedido indicado");
        }

        long yaDevuelto = devolucionRepository.sumarCantidadDevuelta(detalle.getId());
        int disponible = detalle.getCantidad() - Math.toIntExact(yaDevuelto);
        if (solicitud.cantidad() > disponible) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "La cantidad supera las unidades disponibles para devolución");
        }

        Producto producto = productoRepository.buscarParaActualizar(detalle.getProducto().getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Producto no encontrado"));
        if (producto.getStock() > Integer.MAX_VALUE - solicitud.cantidad()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "El stock supera el máximo permitido");
        }

        producto.setStock(producto.getStock() + solicitud.cantidad());
        productoRepository.save(producto);

        Devolucion devolucion = new Devolucion();
        devolucion.setPedido(pedido);
        devolucion.setDetallePedido(detalle);
        devolucion.setRegistradoPor(usuario);
        devolucion.setCantidad(solicitud.cantidad());
        devolucion.setPrecioUnitario(detalle.getPrecioUnitario());
        devolucion.setMonto(detalle.getPrecioUnitario().multiply(
                BigDecimal.valueOf(solicitud.cantidad())));
        devolucion.setMotivo(solicitud.motivo() == null || solicitud.motivo().isBlank()
                ? null : solicitud.motivo().trim());

        return DevolucionResponse.desde(devolucionRepository.save(devolucion));
    }

    public ReporteVentasResponse reporte(LocalDate desde, LocalDate hasta, Long usuarioId) {
        administradorActivo(usuarioId);
        if (desde == null || hasta == null || desde.isAfter(hasta) || hasta.equals(LocalDate.MAX)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "El rango de fechas no es válido");
        }

        var inicio = desde.atStartOfDay();
        var fin = hasta.plusDays(1).atStartOfDay();
        List<Pedido> ventas = pedidoRepository
                .findByEstadoAndFechaGreaterThanEqualAndFechaLessThanOrderByFechaDesc(
                        EstadoPedido.ENTREGADO, inicio, fin);
        List<Devolucion> devoluciones = devolucionRepository
                .findByFechaGreaterThanEqualAndFechaLessThanOrderByFechaDesc(inicio, fin);

        BigDecimal totalVentas = ventas.stream()
                .map(Pedido::getTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalDevoluciones = devoluciones.stream()
                .map(Devolucion::getMonto)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new ReporteVentasResponse(
                desde,
                hasta,
                ventas.size(),
                totalVentas,
                totalDevoluciones,
                totalVentas.subtract(totalDevoluciones),
                ventas.stream().map(VentaReporteResponse::desde).toList(),
                devoluciones.stream().map(DevolucionResponse::desde).toList());
    }

    public List<DevolucionResponse> devolucionesDePedido(Long pedidoId, Long usuarioId) {
        administradorActivo(usuarioId);
        if (!pedidoRepository.existsById(pedidoId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido no encontrado");
        }
        return devolucionRepository.findByPedidoIdOrderByFechaDesc(pedidoId).stream()
                .map(DevolucionResponse::desde)
                .toList();
    }

    private Usuario administradorActivo(Long usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Usuario no encontrado"));
        if (!usuario.isActivo()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Usuario desactivado");
        }
        if (usuario.getRol() != Rol.ADMINISTRADOR) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Solo un administrador puede gestionar ventas y devoluciones");
        }
        return usuario;
    }
}
