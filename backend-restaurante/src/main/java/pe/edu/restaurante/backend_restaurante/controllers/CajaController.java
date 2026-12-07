package pe.edu.restaurante.backend_restaurante.controllers;

import java.time.LocalDate;
import org.springframework.web.bind.annotation.*;
import pe.edu.restaurante.backend_restaurante.dto.CajaDatos.*;
import pe.edu.restaurante.backend_restaurante.services.CajaService;
import pe.edu.restaurante.backend_restaurante.services.EstadisticasService;

@RestController
@RequestMapping("/cobranza")
public class CajaController {
    private final CajaService caja;private final EstadisticasService estadisticas;
    public CajaController(CajaService caja,EstadisticasService estadisticas){this.caja=caja;this.estadisticas=estadisticas;}
    @GetMapping("/caja") public Estado estado(){return caja.estado();}
    @PostMapping("/caja/abrir") public Estado abrir(@RequestBody Apertura datos){return caja.abrir(datos);}
    @PostMapping("/caja/movimientos") public Estado movimiento(@RequestBody NuevoMovimiento datos){return caja.movimiento(datos);}
    @PostMapping("/caja/cerrar") public Turno cerrar(@RequestBody Cierre datos){return caja.cerrar(datos);}
    @GetMapping("/estadisticas") public Estadisticas estadisticas(@RequestParam String desde,@RequestParam String hasta,@RequestParam(defaultValue="false") boolean pruebas){
        try{return estadisticas.consultar(LocalDate.parse(desde),LocalDate.parse(hasta),pruebas);}
        catch(java.time.format.DateTimeParseException e){throw new IllegalArgumentException("Las fechas deben usar el formato año-mes-día.");}
    }
}
