package com.example.servigohex.infrastructure.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    // Nota: los campos LocalTime de los DTO llevan @Schema(type = "string", format = "time", example = ...).
    // Sin eso springdoc los documenta como objeto {hour, minute, second, nano} y el "Try it out" falla.
    // No se usa SpringDocUtils.replaceWithSchema porque anula el ejemplo propio de cada campo.

    @Bean
    public OpenAPI servigoOpenApi() {
        final String schemeName = "bearerAuth";
        return new OpenAPI()
                .info(new Info()
                        .title("API Servigo")
                        .description("Marketplace de servicios: autenticación JWT (RF01-RF02), servicios con planes, "
                                + "horarios y búsqueda en el mapa (RF03-RF07), solicitudes de citas (RF09-RF11) y "
                                + "categorías con cache en Redis y creación asíncrona por RabbitMQ. "
                                + "Para los endpoints protegidos: hacer login, copiar el accessToken y pegarlo en Authorize.")
                        .version("v1"))
                // Requisito global; los endpoints públicos lo anulan con @SecurityRequirements().
                .addSecurityItem(new SecurityRequirement().addList(schemeName))
                .components(new Components()
                        .addSecuritySchemes(schemeName, new SecurityScheme()
                                .name(schemeName)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}
