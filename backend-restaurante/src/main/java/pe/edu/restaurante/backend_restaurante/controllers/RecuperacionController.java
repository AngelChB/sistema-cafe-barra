package pe.edu.restaurante.backend_restaurante.controllers;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import pe.edu.restaurante.backend_restaurante.security.UsuarioPrincipal;
import pe.edu.restaurante.backend_restaurante.services.RecuperacionService;

@RestController
@RequestMapping("/auth/recuperacion")
public class RecuperacionController {
    private final RecuperacionService recuperacion;

    public RecuperacionController(RecuperacionService recuperacion) {
        this.recuperacion = recuperacion;
    }

    @PostMapping("/solicitar")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void solicitar(@RequestBody Solicitud datos) {
        recuperacion.solicitar(datos.login());
    }

    @PostMapping("/enviar-verificacion")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void enviarVerificacion(@AuthenticationPrincipal UsuarioPrincipal usuario) {
        recuperacion.solicitarVerificacion(usuario.getIdusuario());
    }

    @PostMapping("/verificar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verificar(@RequestBody Enlace datos) {
        recuperacion.verificar(datos.token());
    }

    @PostMapping("/restablecer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void restablecer(@RequestBody NuevaClave datos) {
        recuperacion.restablecer(datos.token(), datos.clave());
    }

    public record Solicitud(String login) {}
    public record Enlace(String token) {}
    public record NuevaClave(String token, String clave) {}
}
