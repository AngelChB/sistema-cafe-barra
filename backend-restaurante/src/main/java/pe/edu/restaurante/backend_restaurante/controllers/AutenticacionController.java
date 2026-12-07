package pe.edu.restaurante.backend_restaurante.controllers;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import pe.edu.restaurante.backend_restaurante.dto.LoginRequest;
import pe.edu.restaurante.backend_restaurante.dto.SesionUsuario;
import pe.edu.restaurante.backend_restaurante.security.UsuarioPrincipal;
import pe.edu.restaurante.backend_restaurante.services.AutenticacionService;

@RestController
public class AutenticacionController {

    @Autowired
    private AutenticacionService autenticacionService;

    @Autowired
    private SessionAuthenticationStrategy estrategiaSesion;

    @Autowired
    private SecurityContextRepository repositorioContexto;

    @PostMapping("/auth/login")
    public ResponseEntity<SesionUsuario> iniciarSesion(@RequestBody LoginRequest datos,
            HttpServletRequest peticion, HttpServletResponse respuesta) {

        Authentication resultado = autenticacionService.autenticar(datos);

        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(resultado);
        SecurityContextHolder.setContext(contexto);

        peticion.getSession(true);
        estrategiaSesion.onAuthentication(resultado, peticion, respuesta);
        repositorioContexto.saveContext(contexto, peticion, respuesta);

        UsuarioPrincipal principal = (UsuarioPrincipal) resultado.getPrincipal();
        return ResponseEntity.ok(SesionUsuario.desde(principal));
    }

    @GetMapping("/auth/sesion")
    public ResponseEntity<SesionUsuario> consultarSesion() {
        Authentication actual = SecurityContextHolder.getContext().getAuthentication();
        if (actual == null || !(actual.getPrincipal() instanceof UsuarioPrincipal principal)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No hay una sesión activa.");
        }
        return ResponseEntity.ok(SesionUsuario.desde(principal));
    }

    @GetMapping("/auth/csrf")
    public ResponseEntity<Void> nuevaCsrf(HttpServletRequest peticion) {
        if (peticion.getAttribute(CsrfToken.class.getName()) instanceof CsrfToken token) {
            token.getToken();
        }
        return ResponseEntity.noContent().build();
    }

}
