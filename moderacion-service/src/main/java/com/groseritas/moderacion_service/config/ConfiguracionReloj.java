package com.groseritas.moderacion_service.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Un solo reloj inyectable: las pruebas lo reemplazan para fijar "ahora" (vencimientos, RF-12). */
@Configuration
public class ConfiguracionReloj {

    @Bean
    Clock reloj() {
        return Clock.systemUTC();
    }
}
