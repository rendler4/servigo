package com.example.servigohex.infrastructure.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/**
 * Reloj de la aplicación. Las citas se agendan en hora de Colombia, así que
 * "fecha futura" se evalúa en esa zona y no en la del servidor (que suele ser UTC).
 * Inyectarlo permite fijar la hora en las pruebas.
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock(@Value("${app.zona-horaria:America/Bogota}") String zona) {
        return Clock.system(ZoneId.of(zona));
    }
}
