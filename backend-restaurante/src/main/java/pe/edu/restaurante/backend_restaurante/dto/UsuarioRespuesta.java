package pe.edu.restaurante.backend_restaurante.dto;

import java.util.Comparator;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

import pe.edu.restaurante.backend_restaurante.models.RolModel;
import pe.edu.restaurante.backend_restaurante.models.UsuarioModel;

public record UsuarioRespuesta(Integer idusuario, String nombre, String login, List<RolRespuesta> roles) {

    public record RolRespuesta(Integer idrol, String nombre) {
        public static RolRespuesta desde(RolModel rol) {
            return new RolRespuesta(rol.getIdrol(), rol.getNombre());
        }
    }

    @JsonProperty("usuario")
    public String usuario() {
        return login;
    }

    @JsonProperty("rol")
    public RolRespuesta rol() {
        return roles.size() == 1 ? roles.getFirst() : null;
    }

    public static UsuarioRespuesta desde(UsuarioModel usuario) {
        List<RolRespuesta> roles = usuario.getRoles().stream()
                .map(RolRespuesta::desde)
                .sorted(Comparator.comparing(RolRespuesta::idrol))
                .toList();
        return new UsuarioRespuesta(usuario.getIdusuario(), usuario.getNombre(), usuario.getLogin(), roles);
    }
}
