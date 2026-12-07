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

import pe.edu.restaurante.backend_restaurante.models.RolModel;
import pe.edu.restaurante.backend_restaurante.services.RolService;

@RestController
@RequestMapping("/roles")
public class RolController {

    @Autowired
    private RolService rolService;

    @GetMapping
    public ArrayList<RolModel> listarTodos() {
        return rolService.listarRoles();
    }

    @GetMapping("/{idrol}")
    public ResponseEntity<RolModel> buscarPorId(@PathVariable Integer idrol) {
        RolModel rol = rolService.listarRolPorId(idrol)
                .orElseThrow(() -> new NoSuchElementException("Rol no encontrado."));

        return ResponseEntity.ok(rol);
    }

    @PostMapping
    public ResponseEntity<RolModel> nuevo(@RequestBody RolModel rol) {
        return ResponseEntity.status(HttpStatus.CREATED).body(rolService.nuevoRol(rol));
    }

    @PutMapping("/{idrol}")
    public ResponseEntity<RolModel> actualizar(
            @PathVariable Integer idrol,
            @RequestBody RolModel datos) {

        return ResponseEntity.ok(rolService.actualizarRol(idrol, datos));
    }

    @DeleteMapping("/{idrol}")
    public ResponseEntity<Void> eliminar(@PathVariable Integer idrol) {
        rolService.eliminarRol(idrol);
        return ResponseEntity.noContent().build();
    }

}
