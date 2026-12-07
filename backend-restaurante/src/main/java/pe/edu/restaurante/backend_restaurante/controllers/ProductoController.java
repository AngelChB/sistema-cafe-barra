
package pe.edu.restaurante.backend_restaurante.controllers;

import java.util.ArrayList;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;

import pe.edu.restaurante.backend_restaurante.models.ProductoModel;
import pe.edu.restaurante.backend_restaurante.services.ProductoService;
import pe.edu.restaurante.backend_restaurante.services.FotoProductoService;

@RestController
@RequestMapping("/productos")
public class ProductoController {

    @Autowired
    private ProductoService productoService;

    @GetMapping
    public ArrayList<ProductoModel> listarTodos() {
        return this.productoService.listarProductos();
    }

    @GetMapping("/{idproducto}")
    public Optional<ProductoModel> buscarPorId(
            @PathVariable Integer idproducto) {
        return this.productoService.listarProductoPorId(idproducto);
    }

    @Autowired
    private FotoProductoService fotos;

    @GetMapping("/fotos/{archivo}")
    public ResponseEntity<FileSystemResource> consultarFoto(@PathVariable String archivo) {
        return fotos.consultar(archivo);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ProductoModel nuevoConFoto(@RequestPart ProductoModel producto, @RequestPart MultipartFile foto) {
        return productoService.nuevoProducto(producto, foto);
    }

    @PutMapping(path = "/{idproducto}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProductoModel> actualizarConFoto(@PathVariable Integer idproducto,
            @RequestPart ProductoModel producto, @RequestPart MultipartFile foto) {
        return ResponseEntity.of(Optional.ofNullable(productoService.actualizarProducto(idproducto, producto, foto)));
    }

    @PostMapping
    public ProductoModel nuevo(@RequestBody ProductoModel producto) {
        return this.productoService.nuevoProducto(producto);
    }

    @PutMapping("/{idproducto}")
    public ResponseEntity<ProductoModel> actualizar(
            @PathVariable Integer idproducto,
            @RequestBody ProductoModel datos) {

        ProductoModel producto = productoService.actualizarProducto(idproducto, datos);

        if (producto != null) {
            return ResponseEntity.ok(producto);
        }

        return ResponseEntity.notFound().build();
    }

    @DeleteMapping("/{idproducto}")
    public ResponseEntity<Void> eliminar(@PathVariable Integer idproducto) {

        if (productoService.listarProductoPorId(idproducto).isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        productoService.eliminarProducto(idproducto);
        return ResponseEntity.noContent().build();
    }

}
