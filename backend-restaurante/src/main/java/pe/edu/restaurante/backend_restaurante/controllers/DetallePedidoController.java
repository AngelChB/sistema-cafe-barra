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

import pe.edu.restaurante.backend_restaurante.models.DetallePedidoModel;
import pe.edu.restaurante.backend_restaurante.services.DetallePedidoService;

@RestController
@RequestMapping("/detalles-pedido")
public class DetallePedidoController {

    @Autowired
    private DetallePedidoService detallePedidoService;

    @GetMapping
    public ArrayList<DetallePedidoModel> listarTodos() {
        return detallePedidoService.listarDetalles();
    }

    @GetMapping("/{iddetalle}")
    public ResponseEntity<DetallePedidoModel> buscarPorId(@PathVariable Integer iddetalle) {
        DetallePedidoModel detalle = detallePedidoService.listarDetallePorId(iddetalle)
                .orElseThrow(() -> new NoSuchElementException("Detalle de pedido no encontrado."));

        return ResponseEntity.ok(detalle);
    }

    @GetMapping("/pedido/{idpedido}")
    public ArrayList<DetallePedidoModel> listarPorPedido(@PathVariable Integer idpedido) {
        return detallePedidoService.listarDetallesPorPedido(idpedido);
    }

    @PostMapping
    public ResponseEntity<DetallePedidoModel> nuevo(@RequestBody DetallePedidoModel detalle) {
        return ResponseEntity.status(HttpStatus.CREATED).body(detallePedidoService.nuevoDetalle(detalle));
    }

    @PutMapping("/{iddetalle}")
    public ResponseEntity<DetallePedidoModel> actualizar(
            @PathVariable Integer iddetalle,
            @RequestBody DetallePedidoModel datos) {

        return ResponseEntity.ok(detallePedidoService.actualizarDetalle(iddetalle, datos));
    }

    @DeleteMapping("/{iddetalle}")
    public ResponseEntity<Void> eliminar(@PathVariable Integer iddetalle) {
        detallePedidoService.eliminarDetalle(iddetalle);
        return ResponseEntity.noContent().build();
    }

}
