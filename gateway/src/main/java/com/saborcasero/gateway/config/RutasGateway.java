package com.saborcasero.gateway.config;

import java.net.URI;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;

import static org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.rewritePath;
import static org.springframework.cloud.gateway.server.mvc.filter.BeforeFilterFunctions.uri;
import static org.springframework.cloud.gateway.server.mvc.handler.GatewayRouterFunctions.route;
import static org.springframework.cloud.gateway.server.mvc.handler.HandlerFunctions.http;
import static org.springframework.web.servlet.function.RequestPredicates.path;

@Configuration
public class RutasGateway {

    @Bean
    RouterFunction<ServerResponse> rutasPublicas(
            @Value("${saborcasero.backend-uri}") URI backendUri) {
        return alias("catalogo", "/api/v1/catalogo", "/api/v1/productos", backendUri)
                .and(alias("ventas", "/api/v1/ventas", "/api/v1/pedidos", backendUri))
                .and(alias("cuentas", "/api/v1/cuentas", "/api/v1/usuarios", backendUri))
                .and(alias("sesion", "/api/v1/sesion", "/api/v1/auth", backendUri));
    }

    private RouterFunction<ServerResponse> alias(
            String id,
            String rutaPublica,
            String rutaInterna,
            URI backendUri) {
        String patron = "^" + Pattern.quote(rutaPublica) + "(?<segment>/.*)?$";
        String reemplazo = rutaInterna + "${segment}";

        return route(id)
                .route(path(rutaPublica).or(path(rutaPublica + "/**")), http())
                .before(uri(backendUri.toString()))
                .before(rewritePath(patron, reemplazo))
                .build();
    }
}
