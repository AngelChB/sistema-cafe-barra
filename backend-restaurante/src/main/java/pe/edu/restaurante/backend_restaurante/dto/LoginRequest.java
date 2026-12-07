package pe.edu.restaurante.backend_restaurante.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

public record LoginRequest(@JsonAlias("usuario") String login, String clave) {
}
