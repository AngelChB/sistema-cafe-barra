package pe.edu.restaurante.backend_restaurante.dto;

import java.util.List;

import pe.edu.restaurante.backend_restaurante.security.UsuarioPrincipal;

public record SesionUsuario(Integer idusuario, String nombre, String login, List<String> roles,
        List<OpcionSesion> opciones) {

    public static SesionUsuario desde(UsuarioPrincipal principal) {
        return new SesionUsuario(principal.getIdusuario(), principal.getNombre(), principal.getUsername(),
                principal.getRoles(), principal.getOpciones());
    }
}
