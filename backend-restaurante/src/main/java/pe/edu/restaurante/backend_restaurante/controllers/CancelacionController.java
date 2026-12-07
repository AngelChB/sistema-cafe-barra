package pe.edu.restaurante.backend_restaurante.controllers;

import java.util.List;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import pe.edu.restaurante.backend_restaurante.services.CancelacionService;
import pe.edu.restaurante.backend_restaurante.dto.CancelacionDatos.*;

@RestController

public class CancelacionController {
    private final CancelacionService servicio;
    public CancelacionController(CancelacionService servicio){this.servicio=servicio;}
    @GetMapping("/cancelaciones") public List<Registro> listar(){return servicio.listar();}
    @GetMapping("/cancelaciones/pausados") public List<Integer> pausados(){return servicio.pausados();}
    @PutMapping("/cancelaciones/{id}/resolver") public Registro resolver(@PathVariable long id,@RequestBody Decision datos){return servicio.resolver(id,datos);}
    @GetMapping(value="/cancelaciones/{id}/evidencia",produces=MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> evidencia(@PathVariable long id){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("X-Content-Type-Options","nosniff").body(servicio.evidencia(id));}
}
