package pe.edu.restaurante.backend_restaurante.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonAlias;

public record UsuarioNuevo(String nombre, @JsonAlias("usuario") String login, String clave,
        Integer idrol, List<Integer> idroles) {
}
