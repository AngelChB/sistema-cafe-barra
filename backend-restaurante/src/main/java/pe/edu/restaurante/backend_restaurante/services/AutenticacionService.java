package pe.edu.restaurante.backend_restaurante.services;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import pe.edu.restaurante.backend_restaurante.dto.LoginRequest;

@Service
public class AutenticacionService {

    private final AuthenticationManager gestorAutenticacion;

    public AutenticacionService(AuthenticationManager gestorAutenticacion) {
        this.gestorAutenticacion = gestorAutenticacion;
    }

    public Authentication autenticar(LoginRequest datos) {
        if (datos == null || datos.login() == null || datos.login().isBlank()
                || datos.clave() == null || datos.clave().isBlank()) {
            throw new IllegalArgumentException("El usuario y la contraseña son obligatorios.");
        }

        try {
            return gestorAutenticacion.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(datos.login().trim(), datos.clave()));
        } catch (AuthenticationServiceException ex) {
            throw ex;
        } catch (AuthenticationException ex) {
            throw new BadCredentialsException("Usuario o contraseña incorrectos.");
        }
    }

}
