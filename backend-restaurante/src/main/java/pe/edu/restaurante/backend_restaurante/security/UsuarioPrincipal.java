package pe.edu.restaurante.backend_restaurante.security;

import java.util.Collection;
import java.util.List;
import java.util.Locale;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import pe.edu.restaurante.backend_restaurante.dto.OpcionSesion;
import pe.edu.restaurante.backend_restaurante.models.RolModel;
import pe.edu.restaurante.backend_restaurante.models.UsuarioModel;

public class UsuarioPrincipal implements UserDetails, CredentialsContainer {

    private final Integer idusuario;
    private final String nombre;
    private final String login;
    private String claveGuardada;
    private final List<String> roles;
    private final List<OpcionSesion> opciones;

    public UsuarioPrincipal(Integer idusuario, String nombre, String login, String claveGuardada,
            List<String> roles, List<OpcionSesion> opciones) {
        this.idusuario = idusuario;
        this.nombre = nombre;
        this.login = login;
        this.claveGuardada = claveGuardada;
        this.roles = roles.stream().map(UsuarioPrincipal::normalizarRol).distinct().sorted().toList();
        this.opciones = List.copyOf(opciones);
    }

    public static UsuarioPrincipal desde(UsuarioModel usuario, List<OpcionSesion> opciones) {
        List<String> roles = usuario.getRoles().stream().map(RolModel::getNombre).toList();
        return new UsuarioPrincipal(usuario.getIdusuario(), usuario.getNombre(), usuario.getLogin(),
                usuario.getClave(), roles, opciones);
    }

    public static UsuarioPrincipal actual() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion != null && autenticacion.isAuthenticated()
                && autenticacion.getPrincipal() instanceof UsuarioPrincipal principal) {
            return principal;
        }
        return null;
    }

    private static String normalizarRol(String nombreRol) {
        return nombreRol.trim().toUpperCase(Locale.ROOT);
    }

    public Integer getIdusuario() {
        return idusuario;
    }

    public String getNombre() {
        return nombre;
    }

    public List<String> getRoles() {
        return roles;
    }

    public List<OpcionSesion> getOpciones() {
        return opciones;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return roles.stream().map(rol -> new SimpleGrantedAuthority("ROLE_" + rol)).toList();
    }

    @Override
    public String getPassword() {
        return claveGuardada;
    }

    @Override
    public void eraseCredentials() {
        claveGuardada = null;
    }

    @Override
    public String getUsername() {
        return login;
    }
}
