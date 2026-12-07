package pe.edu.restaurante.backend_restaurante.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;

@Configuration
@PropertySource(value = "file:${RESTAURANTE_CORREO_CONFIG:correo.local.properties}", ignoreResourceNotFound = true)
public class CorreoConfig {
}
