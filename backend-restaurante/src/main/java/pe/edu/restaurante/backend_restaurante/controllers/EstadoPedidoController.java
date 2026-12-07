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

import pe.edu.restaurante.backend_restaurante.models.EstadoPedidoModel;
import pe.edu.restaurante.backend_restaurante.services.EstadoPedidoService;

@RestController
@RequestMapping("/estados-pedido")
public class EstadoPedidoController {

    @Autowired
    private EstadoPedidoService estadoPedidoService;

    @GetMapping
    public ArrayList<EstadoPedidoModel> listarTodos() {
        return estadoPedidoService.listarEstados();
    }

    @GetMapping("/{idestado}")
    public ResponseEntity<EstadoPedidoModel> buscarPorId(@PathVariable Integer idestado) {
        EstadoPedidoModel estado = estadoPedidoService.listarEstadoPorId(idestado)
                .orElseThrow(() -> new NoSuchElementException("Estado de pedido no encontrado."));

        return ResponseEntity.ok(estado);
    }

    @PostMapping
    public ResponseEntity<EstadoPedidoModel> nuevo(@RequestBody EstadoPedidoModel estado) {
        return ResponseEntity.status(HttpStatus.CREATED).body(estadoPedidoService.nuevoEstado(estado));
    }

    @PutMapping("/{idestado}")
    public ResponseEntity<EstadoPedidoModel> actualizar(
            @PathVariable Integer idestado,
            @RequestBody EstadoPedidoModel datos) {

        return ResponseEntity.ok(estadoPedidoService.actualizarEstado(idestado, datos));
    }

    @DeleteMapping("/{idestado}")
    public ResponseEntity<Void> eliminar(@PathVariable Integer idestado) {
        estadoPedidoService.eliminarEstado(idestado);
        return ResponseEntity.noContent().build();
    }

}
