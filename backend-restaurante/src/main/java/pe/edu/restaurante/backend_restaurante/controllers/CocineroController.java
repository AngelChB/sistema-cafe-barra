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

import pe.edu.restaurante.backend_restaurante.models.CocineroModel;
import pe.edu.restaurante.backend_restaurante.services.CocineroService;

@RestController
@RequestMapping("/cocineros")
public class CocineroController {

    @Autowired
    private CocineroService cocineroService;

    @GetMapping
    public ArrayList<CocineroModel> listarTodos() {
        return cocineroService.listarCocineros();
    }

    @GetMapping("/{idcocinero}")
    public ResponseEntity<CocineroModel> buscarPorId(@PathVariable Integer idcocinero) {
        CocineroModel cocinero = cocineroService.listarCocineroPorId(idcocinero)
                .orElseThrow(() -> new NoSuchElementException("Cocinero no encontrado."));

        return ResponseEntity.ok(cocinero);
    }

    @PostMapping
    public ResponseEntity<CocineroModel> nuevo(@RequestBody CocineroModel cocinero) {
        return ResponseEntity.status(HttpStatus.CREATED).body(cocineroService.nuevoCocinero(cocinero));
    }

    @DeleteMapping("/{idcocinero}")
    public ResponseEntity<Void> eliminar(@PathVariable Integer idcocinero) {
        cocineroService.eliminarCocinero(idcocinero);
        return ResponseEntity.noContent().build();
    }

}
