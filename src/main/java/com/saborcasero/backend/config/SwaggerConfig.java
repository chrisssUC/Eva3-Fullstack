package com.saborcasero.backend.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI saborCaseroOpenAPI() {

        return new OpenAPI()
                .info(new Info()
                        .title("SaborCasero API REST")
                        .version("1.0.0")
                        .description(
                            "Sistema de gestión de productos, "
                            + "usuarios y pedidos de SaborCasero."
                        ));
    }
}