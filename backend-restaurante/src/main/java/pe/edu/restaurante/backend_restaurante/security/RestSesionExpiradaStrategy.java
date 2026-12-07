package pe.edu.restaurante.backend_restaurante.security;

import java.io.IOException;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpSession;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.session.SessionInformationExpiredEvent;
import org.springframework.security.web.session.SessionInformationExpiredStrategy;

public class RestSesionExpiradaStrategy implements SessionInformationExpiredStrategy {

    @Override
    public void onExpiredSessionDetected(SessionInformationExpiredEvent evento)
            throws IOException, ServletException {

        HttpSession sesion = evento.getRequest().getSession(false);
        if (sesion != null) {
            sesion.invalidate();
        }
        SecurityContextHolder.clearContext();

        evento.getResponse().setStatus(HttpStatus.UNAUTHORIZED.value());
        evento.getResponse().setContentType(MediaType.APPLICATION_JSON_VALUE);
        evento.getResponse().setCharacterEncoding(java.nio.charset.StandardCharsets.UTF_8.name());
        evento.getResponse().getWriter().write("{\"mensaje\":\"No autenticado.\"}");
    }

}
