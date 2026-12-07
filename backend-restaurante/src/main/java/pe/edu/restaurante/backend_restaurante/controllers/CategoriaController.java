package pe.edu.restaurante.backend_restaurante.controllers;

import java.util.ArrayList;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import pe.edu.restaurante.backend_restaurante.models.CategoriaModel;
import pe.edu.restaurante.backend_restaurante.services.CategoriaService;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

@RestController
@RequestMapping("/categorias")
public class CategoriaController {
    @Autowired
    private CategoriaService categoriaService;

    @GetMapping
    public ArrayList<CategoriaModel> listarTodos() {
        return this.categoriaService.listarCategorias();
    }

    @PostMapping
    public CategoriaModel nuevo(@RequestBody CategoriaModel entity) {
        return this.categoriaService.nuevaCategoria(entity);
    }

    @GetMapping("/{idcategoria}")
    public Optional<CategoriaModel> buscarPorId(
            @PathVariable Integer idcategoria) {
        return categoriaService.listarCategoriaPorId(idcategoria);
    }

    @PutMapping("/{idcategoria}")
    public ResponseEntity<CategoriaModel> actualizar(
            @PathVariable Integer idcategoria,
            @RequestBody CategoriaModel datos) {

        CategoriaModel categoria = categoriaService.actualizarCategoria(idcategoria, datos);

        if (categoria != null) {
            return ResponseEntity.ok(categoria);
        }

        return ResponseEntity.notFound().build();
    }

    @DeleteMapping("/{idcategoria}")
    public ResponseEntity<Void> eliminar(@PathVariable Integer idcategoria) {

        if (categoriaService.listarCategoriaPorId(idcategoria).isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        categoriaService.eliminarCategoria(idcategoria);
        return ResponseEntity.noContent().build();
    }

}
