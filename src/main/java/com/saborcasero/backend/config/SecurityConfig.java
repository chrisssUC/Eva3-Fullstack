package com.saborcasero.backend.config;

import com.saborcasero.backend.security.JwtRoleConverter;
import jakarta.servlet.DispatcherType;
import lombok.RequiredArgsConstructor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtRoleConverter jwtRoleConverter;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .formLogin(form -> form.disable())
            .httpBasic(basic -> basic.disable())
            .authorizeHttpRequests(auth -> auth
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/auth/registro", "/api/v1/auth/login", "/api/v1/auth/renovar", "/api/v1/auth/logout").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/auth/me").authenticated()

                // Productos
                .requestMatchers(HttpMethod.GET, "/api/v1/productos", "/api/v1/productos/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/productos").hasRole("ADMINISTRADOR")
                .requestMatchers(HttpMethod.PUT, "/api/v1/productos/**").hasRole("ADMINISTRADOR")
                .requestMatchers(HttpMethod.DELETE, "/api/v1/productos/**").hasRole("ADMINISTRADOR")

                // Reportes y devoluciones
                .requestMatchers(HttpMethod.GET, "/api/v1/pedidos/reportes")
                    .hasRole("ADMINISTRADOR")
                .requestMatchers(HttpMethod.GET, "/api/v1/pedidos/*/devoluciones")
                    .hasRole("ADMINISTRADOR")
                .requestMatchers(HttpMethod.POST, "/api/v1/pedidos/*/devoluciones")
                    .hasRole("ADMINISTRADOR")

                // Administración de usuarios del sistema
                .requestMatchers(HttpMethod.GET, "/api/v1/usuarios", "/api/v1/usuarios/**")
                    .hasRole("ADMINISTRADOR")
                .requestMatchers(HttpMethod.POST, "/api/v1/usuarios")
                    .hasRole("ADMINISTRADOR")
                .requestMatchers(HttpMethod.PUT, "/api/v1/usuarios/**")
                    .hasRole("ADMINISTRADOR")
                .requestMatchers(HttpMethod.DELETE, "/api/v1/usuarios/**")
                    .hasRole("ADMINISTRADOR")

                // Pedidos: la capa Service verifica propiedad y estado.
                .requestMatchers(HttpMethod.GET, "/api/v1/pedidos", "/api/v1/pedidos/*", "/api/v1/pedidos/*/detalles")
                    .hasAnyRole("CLIENTE", "MESERO", "COCINERO", "JEFE_COCINA", "REPARTIDOR", "ADMINISTRADOR", "VENDEDOR")
                .requestMatchers(HttpMethod.POST, "/api/v1/pedidos")
                    .hasAnyRole("CLIENTE", "MESERO", "ADMINISTRADOR")
                .requestMatchers(HttpMethod.PATCH, "/api/v1/pedidos/*/estado")
                    .hasAnyRole("MESERO", "COCINERO", "JEFE_COCINA", "REPARTIDOR", "ADMINISTRADOR")
                .requestMatchers(HttpMethod.PATCH, "/api/v1/pedidos/*/repartidor")
                    .hasAnyRole("JEFE_COCINA", "ADMINISTRADOR")

                .anyRequest().denyAll()
            )
            .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtRoleConverter)));

        return http.build();
    }
}
