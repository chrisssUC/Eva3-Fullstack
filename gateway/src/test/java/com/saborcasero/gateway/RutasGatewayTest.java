package com.saborcasero.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RutasGatewayTest {

    private static final AtomicReference<String> ULTIMO_METODO = new AtomicReference<>();
    private static final AtomicReference<String> ULTIMA_RUTA = new AtomicReference<>();
    private static final HttpServer BACKEND = crearBackendFalso();

    @LocalServerPort
    private int puertoGateway;

    @DynamicPropertySource
    static void configurarBackend(DynamicPropertyRegistry propiedades) {
        propiedades.add("saborcasero.backend-uri",
                () -> "http://127.0.0.1:" + BACKEND.getAddress().getPort());
    }

    @AfterAll
    static void detenerBackend() {
        BACKEND.stop(0);
    }

    @Test
    void ocultaLaRutaDeProductosYConservaQueryYMetodo() throws Exception {
        HttpResponse<String> respuesta = enviar("GET", "/api/v1/catalogo/42?vista=detalles");

        assertEquals(200, respuesta.statusCode());
        assertEquals("GET", ULTIMO_METODO.get());
        assertEquals("/api/v1/productos/42?vista=detalles", ULTIMA_RUTA.get());
    }

    @Test
    void ocultaLaRutaDePedidos() throws Exception {
        HttpResponse<String> respuesta = enviar("POST", "/api/v1/ventas");

        assertEquals(200, respuesta.statusCode());
        assertEquals("POST", ULTIMO_METODO.get());
        assertEquals("/api/v1/pedidos", ULTIMA_RUTA.get());
    }

    @Test
    void ocultaLaRutaDeUsuariosYAuth() throws Exception {
        HttpResponse<String> cuentas = enviar("DELETE", "/api/v1/cuentas/8");
        assertEquals(200, cuentas.statusCode());
        assertEquals("DELETE", ULTIMO_METODO.get());
        assertEquals("/api/v1/usuarios/8", ULTIMA_RUTA.get());

        HttpResponse<String> sesion = enviar("POST", "/api/v1/sesion/login");
        assertEquals(200, sesion.statusCode());
        assertEquals("POST", ULTIMO_METODO.get());
        assertEquals("/api/v1/auth/login", ULTIMA_RUTA.get());
    }

    private HttpResponse<String> enviar(String metodo, String ruta) throws Exception {
        HttpRequest.Builder solicitud = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + puertoGateway + ruta));
        if ("GET".equals(metodo)) {
            solicitud.GET();
        } else {
            solicitud.method(metodo, HttpRequest.BodyPublishers.ofString("{}"));
        }
        return HttpClient.newHttpClient().send(
                solicitud.header("Content-Type", "application/json").build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private static HttpServer crearBackendFalso() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/", intercambio -> {
                ULTIMO_METODO.set(intercambio.getRequestMethod());
                ULTIMA_RUTA.set(intercambio.getRequestURI().toString());
                byte[] cuerpo = "{\"ok\":true}".getBytes(StandardCharsets.UTF_8);
                intercambio.getResponseHeaders().set("Content-Type", "application/json");
                intercambio.sendResponseHeaders(200, cuerpo.length);
                try (var salida = intercambio.getResponseBody()) {
                    salida.write(cuerpo);
                }
            });
            server.start();
            return server;
        } catch (IOException error) {
            throw new ExceptionInInitializerError(error);
        }
    }
}
