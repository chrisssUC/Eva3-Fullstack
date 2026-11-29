package com.saborcasero.backend.controller;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import com.saborcasero.backend.config.SecurityConfig;
import com.saborcasero.backend.model.DetallePedido;
import com.saborcasero.backend.model.Pedido;
import com.saborcasero.backend.model.Producto;
import com.saborcasero.backend.model.Rol;
import com.saborcasero.backend.model.Usuario;
import com.saborcasero.backend.repository.DetallePedidoRepository;
import com.saborcasero.backend.repository.PedidoRepository;
import com.saborcasero.backend.repository.ProductoRepository;
import com.saborcasero.backend.repository.UsuarioRepository;
import com.saborcasero.backend.security.JwtRoleConverter;
import com.saborcasero.backend.service.DetallePedidoService;
import com.saborcasero.backend.service.PedidoService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DetallePedidoController.class)
@Import({SecurityConfig.class, JwtRoleConverter.class, DetallePedidoService.class, PedidoService.class})
class DetallePedidoControllerTest {

    private static final String RUTA = "/api/pedidos/42/detalles";
    private static final String AUTORIZACION = "Bearer prueba";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private UsuarioRepository usuarios;

    @MockitoBean
    private PedidoRepository pedidos;

    @MockitoBean
    private ProductoRepository productos;

    @MockitoBean
    private DetallePedidoRepository detalles;

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"CLIENTE", "REPARTIDOR"})
    void devuelveDetallesAlClientePropietarioYAlRepartidorAsignado(Rol rol) throws Exception {
        Usuario usuario = autenticar(rol);
        Pedido pedido = new Pedido();
        pedido.setCliente(rol == Rol.CLIENTE ? usuario : usuario(8L, Rol.CLIENTE));
        pedido.setRepartidor(rol == Rol.REPARTIDOR ? usuario : null);
        when(pedidos.findById(42L)).thenReturn(Optional.of(pedido));

        Producto producto = new Producto();
        producto.setId(3L);
        producto.setNombre("Empanada");
        DetallePedido detalle = new DetallePedido();
        detalle.setId(5L);
        detalle.setProducto(producto);
        detalle.setCantidad(2);
        detalle.setPrecioUnitario(new BigDecimal("1500"));
        when(detalles.findByPedidoId(42L)).thenReturn(List.of(detalle));

        mvc.perform(get(RUTA).header(HttpHeaders.AUTHORIZATION, AUTORIZACION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nombreProducto").value("Empanada"))
                .andExpect(jsonPath("$[0].subtotal").value(3000));
    }

    @Test
    void rechazaLaSolicitudSinToken() throws Exception {
        mvc.perform(get(RUTA)).andExpect(status().isUnauthorized());

        verifyNoInteractions(pedidos, detalles);
    }

    @Test
    void rechazaElTokenInvalido() throws Exception {
        when(jwtDecoder.decode("prueba")).thenThrow(new BadJwtException("Token inválido"));

        mvc.perform(get(RUTA).header(HttpHeaders.AUTHORIZATION, AUTORIZACION))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(pedidos, detalles);
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"CLIENTE", "REPARTIDOR"})
    void deniegaElPedidoFueraDelAlcanceDelUsuario(Rol rol) throws Exception {
        autenticar(rol);
        Pedido pedido = new Pedido();
        pedido.setCliente(usuario(8L, Rol.CLIENTE));
        pedido.setRepartidor(usuario(9L, Rol.REPARTIDOR));
        when(pedidos.findById(42L)).thenReturn(Optional.of(pedido));

        mvc.perform(get(RUTA).header(HttpHeaders.AUTHORIZATION, AUTORIZACION))
                .andExpect(status().isForbidden());

        verifyNoInteractions(detalles);
    }

    @Test
    void devuelve404SiElPedidoNoExiste() throws Exception {
        autenticar(Rol.CLIENTE);
        when(pedidos.findById(42L)).thenReturn(Optional.empty());

        mvc.perform(get(RUTA).header(HttpHeaders.AUTHORIZATION, AUTORIZACION))
                .andExpect(status().isNotFound());

        verifyNoInteractions(detalles);
    }

    private Usuario autenticar(Rol rol) {
        Usuario usuario = usuario(7L, rol);
        when(jwtDecoder.decode("prueba")).thenReturn(Jwt.withTokenValue("prueba")
                .header("alg", "HS256")
                .subject(usuario.getId().toString())
                .build());
        when(usuarios.findById(usuario.getId())).thenReturn(Optional.of(usuario));
        return usuario;
    }

    private Usuario usuario(Long id, Rol rol) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setRol(rol);
        return usuario;
    }
}
