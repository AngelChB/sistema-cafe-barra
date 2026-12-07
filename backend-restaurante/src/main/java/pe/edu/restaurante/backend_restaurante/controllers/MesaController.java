package pe.edu.restaurante.backend_restaurante.controllers;

import java.util.ArrayList;
import java.util.NoSuchElementException;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import pe.edu.restaurante.backend_restaurante.models.MesaModel;
import pe.edu.restaurante.backend_restaurante.services.MesaService;

@RestController
@RequestMapping("/mesas")
public class MesaController {

    @Autowired
    private MesaService mesaService;

    @GetMapping
    public ArrayList<MesaModel> listarTodos() {
        return mesaService.listarMesas();
    }

    @GetMapping("/{idmesa}")
    public ResponseEntity<MesaModel> buscarPorId(@PathVariable Integer idmesa) {
        MesaModel mesa = mesaService.listarMesaPorId(idmesa)
                .orElseThrow(() -> new NoSuchElementException("Mesa no encontrada."));

        return ResponseEntity.ok(mesa);
    }

    @PostMapping
    public ResponseEntity<MesaModel> nuevo(@RequestBody MesaModel mesa) {
        return ResponseEntity.status(HttpStatus.CREATED).body(mesaService.nuevaMesa(mesa));
    }

    @PutMapping("/{idmesa}")
    public ResponseEntity<MesaModel> actualizar(
            @PathVariable Integer idmesa,
            @RequestBody MesaModel datos) {

        return ResponseEntity.ok(mesaService.actualizarMesa(idmesa, datos));
    }

    @DeleteMapping("/{idmesa}")
    public ResponseEntity<Void> eliminar(@PathVariable Integer idmesa) {
        mesaService.eliminarMesa(idmesa);
        return ResponseEntity.noContent().build();
    }

}
