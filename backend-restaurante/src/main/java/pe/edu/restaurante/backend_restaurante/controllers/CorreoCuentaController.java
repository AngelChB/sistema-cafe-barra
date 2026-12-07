package pe.edu.restaurante.backend_restaurante.controllers;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pe.edu.restaurante.backend_restaurante.services.CorreoCuentaService;

@RestController
@RequestMapping("/usuarios/{idusuario}/correo")
public class CorreoCuentaController {
    private final CorreoCuentaService servicio;
    public record Entrada(String correo) {}

    public CorreoCuentaController(CorreoCuentaService servicio) { this.servicio = servicio; }

    @GetMapping
    public CorreoCuentaService.Datos consultar(@PathVariable int idusuario) {
        return servicio.consultar(idusuario);
    }

    @PutMapping
    public CorreoCuentaService.Datos guardar(@PathVariable int idusuario, @RequestBody Entrada entrada) {
        return servicio.guardar(idusuario, entrada.correo());
    }

    @PostMapping("/verificacion")
    public ResponseEntity<Void> verificar(@PathVariable int idusuario) {
        servicio.enviarVerificacion(idusuario);
        return ResponseEntity.accepted().build();
    }
}
