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
import com.saborcasero.backend.repository.DevolucionRepository;
import com.saborcasero.backend.repository.PedidoRepository;
import com.saborcasero.backend.repository.ProductoRepository;
import com.saborcasero.backend.repository.UsuarioRepository;
import com.saborcasero.backend.security.JwtRoleConverter;
import com.saborcasero.backend.security.SesionService;
import com.saborcasero.backend.service.DetallePedidoService;
import com.saborcasero.backend.service.PedidoService;
import com.saborcasero.backend.service.ProductoService;
import com.saborcasero.backend.service.UsuarioService;
import com.saborcasero.backend.service.VentasService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({DetallePedidoController.class, PedidoController.class, ProductoController.class, UsuarioController.class, VentasController.class})
@Import({SecurityConfig.class, JwtRoleConverter.class, DetallePedidoService.class, PedidoService.class, ProductoService.class})
class DetallePedidoControllerTest {

    private static final String RUTA = "/api/v1/pedidos/42/detalles";
    private static final String AUTORIZACION = "Bearer prueba";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private SesionService sesiones;

    @MockitoBean
    private UsuarioRepository usuarios;

    @MockitoBean
    private UsuarioService usuariosAdmin;

    @MockitoBean
    private VentasService ventasService;

    @MockitoBean
    private PedidoRepository pedidos;

    @MockitoBean
    private ProductoRepository productos;

    @MockitoBean
    private DetallePedidoRepository detalles;

    @MockitoBean
    private DevolucionRepository devoluciones;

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

    @Test
    void permiteAlVendedorConsultarProductosYPedidos() throws Exception {
        autenticar(Rol.VENDEDOR);
        Pedido pedido = new Pedido();
        pedido.setId(42L);
        pedido.setCliente(usuario(8L, Rol.CLIENTE));
        Producto producto = new Producto();
        producto.setId(3L);
        when(pedidos.findAll()).thenReturn(List.of(pedido));
        when(pedidos.findById(42L)).thenReturn(Optional.of(pedido));
        when(productos.findAll()).thenReturn(List.of(producto));
        when(productos.findById(3L)).thenReturn(Optional.of(producto));
        when(detalles.findByPedidoId(42L)).thenReturn(List.of());

        for (String ruta : List.of("/api/v1/productos", "/api/v1/productos/3", "/api/v1/pedidos", "/api/v1/pedidos/42", RUTA)) {
            mvc.perform(get(ruta).header(HttpHeaders.AUTHORIZATION, AUTORIZACION))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void limitaLaAdministracionDeUsuariosAlRolAdministrador() throws Exception {
        autenticar(Rol.VENDEDOR);
        mvc.perform(get("/api/v1/usuarios").header(HttpHeaders.AUTHORIZATION, AUTORIZACION))
                .andExpect(status().isForbidden());

        autenticar(Rol.ADMINISTRADOR);
        when(usuariosAdmin.listarAdmin()).thenReturn(List.of());
        mvc.perform(get("/api/v1/usuarios").header(HttpHeaders.AUTHORIZATION, AUTORIZACION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void limitaReportesYDevolucionesAlAdministrador() throws Exception {
        autenticar(Rol.VENDEDOR);
        mvc.perform(get("/api/v1/pedidos/reportes")
                        .param("desde", "2026-12-01")
                        .param("hasta", "2026-12-31")
                        .header(HttpHeaders.AUTHORIZATION, AUTORIZACION))
                .andExpect(status().isForbidden());
        mvc.perform(request(HttpMethod.POST, "/api/v1/pedidos/42/devoluciones")
                        .contentType("application/json")
                        .content("{\"detallePedidoId\":7,\"cantidad\":1}")
                        .header(HttpHeaders.AUTHORIZATION, AUTORIZACION))
                .andExpect(status().isForbidden());

        verifyNoInteractions(ventasService);
    }

    @ParameterizedTest
    @CsvSource({
            "POST, /api/v1/productos",
            "PUT, /api/v1/productos/3",
            "DELETE, /api/v1/productos/3",
            "POST, /api/v1/pedidos",
            "PATCH, /api/v1/pedidos/42/estado",
            "PATCH, /api/v1/pedidos/42/repartidor"
    })
    void rechazaLasEscriturasDelVendedor(String metodo, String ruta) throws Exception {
        autenticar(Rol.VENDEDOR);

        mvc.perform(request(HttpMethod.valueOf(metodo), ruta).header(HttpHeaders.AUTHORIZATION, AUTORIZACION))
                .andExpect(status().isForbidden());

        verifyNoInteractions(productos, pedidos, detalles);
    }

    private Usuario autenticar(Rol rol) {
        Usuario usuario = usuario(7L, rol);
        when(jwtDecoder.decode("prueba")).thenReturn(Jwt.withTokenValue("prueba")
                .header("alg", "HS256")
                .subject(usuario.getId().toString())
                .claim("sid", "sesion-prueba")
                .build());
        when(usuarios.findById(usuario.getId())).thenReturn(Optional.of(usuario));
        when(sesiones.vigente("sesion-prueba", usuario.getId())).thenReturn(true);
        return usuario;
    }

    private Usuario usuario(Long id, Rol rol) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setRol(rol);
        return usuario;
    }
}
