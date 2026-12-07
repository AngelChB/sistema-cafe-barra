package pe.edu.restaurante.backend_restaurante.controllers;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.edu.restaurante.backend_restaurante.services.RedLocalService;

@RestController
@RequestMapping("/mesas/qr")
public class RedQrController {
    private final RedLocalService red;
    public record Direccion(String host) {}

    public RedQrController(RedLocalService red) { this.red = red; }

    @GetMapping("/red")
    public ResponseEntity<Direccion> direccion() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new Direccion(red.detectar()));
    }
}
