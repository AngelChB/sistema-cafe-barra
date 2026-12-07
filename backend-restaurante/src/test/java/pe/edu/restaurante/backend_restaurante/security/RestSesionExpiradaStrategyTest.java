package pe.edu.restaurante.backend_restaurante.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Date;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.web.session.SessionInformationExpiredEvent;

class RestSesionExpiradaStrategyTest {

    @Test
    @DisplayName("sesión expirada: 401 JSON, sesión invalidada y contexto limpio")
    void respuesta() throws Exception {
        MockHttpServletRequest peticion = new MockHttpServletRequest();
        MockHttpSession sesion = new MockHttpSession();
        peticion.setSession(sesion);
        MockHttpServletResponse respuesta = new MockHttpServletResponse();

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("alguien", null));

        SessionInformation informacion = new SessionInformation("principal", sesion.getId(), new Date());
        SessionInformationExpiredEvent evento = new SessionInformationExpiredEvent(
                informacion, peticion, respuesta);

        new RestSesionExpiradaStrategy().onExpiredSessionDetected(evento);

        assertEquals(401, respuesta.getStatus());
        assertTrue(respuesta.getContentType().startsWith("application/json"),
                "la respuesta debe ser JSON");
        assertTrue(respuesta.getContentAsString().contains("\"mensaje\":\"No autenticado.\""));
        assertTrue(sesion.isInvalid(), "la HttpSession debe invalidarse");
        assertEquals(null, SecurityContextHolder.getContext().getAuthentication(),
                "el contexto de seguridad debe quedar limpio");
        SecurityContextHolder.clearContext();
    }

}
