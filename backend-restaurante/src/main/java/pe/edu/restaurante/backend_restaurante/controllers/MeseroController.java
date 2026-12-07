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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import pe.edu.restaurante.backend_restaurante.models.MeseroModel;
import pe.edu.restaurante.backend_restaurante.services.MeseroService;

@RestController
@RequestMapping("/meseros")
public class MeseroController {

    @Autowired
    private MeseroService meseroService;

    @GetMapping
    public ArrayList<MeseroModel> listarTodos() {
        return meseroService.listarMeseros();
    }

    @GetMapping("/{idmesero}")
    public ResponseEntity<MeseroModel> buscarPorId(@PathVariable Integer idmesero) {
        MeseroModel mesero = meseroService.listarMeseroPorId(idmesero)
                .orElseThrow(() -> new NoSuchElementException("Mesero no encontrado."));

        return ResponseEntity.ok(mesero);
    }

    @PostMapping
    public ResponseEntity<MeseroModel> nuevo(@RequestBody MeseroModel mesero) {
        return ResponseEntity.status(HttpStatus.CREATED).body(meseroService.nuevoMesero(mesero));
    }

    @DeleteMapping("/{idmesero}")
    public ResponseEntity<Void> eliminar(@PathVariable Integer idmesero) {
        meseroService.eliminarMesero(idmesero);
        return ResponseEntity.noContent().build();
    }

}
