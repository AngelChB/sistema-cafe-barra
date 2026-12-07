package pe.edu.restaurante.backend_restaurante.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonAlias;

public record UsuarioEdicion(String nombre, @JsonAlias("usuario") String login,
        Integer idrol, List<Integer> idroles) {
}
