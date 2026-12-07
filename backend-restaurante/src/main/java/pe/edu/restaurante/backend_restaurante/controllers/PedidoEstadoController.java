package pe.edu.restaurante.backend_restaurante.controllers;

import java.util.ArrayList;
import java.util.NoSuchElementException;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import pe.edu.restaurante.backend_restaurante.models.PedidoEstadoModel;
import pe.edu.restaurante.backend_restaurante.services.PedidoEstadoService;

@RestController
@RequestMapping("/historial-pedidos")
public class PedidoEstadoController {

    @Autowired
    private PedidoEstadoService pedidoEstadoService;

    @GetMapping
    public ArrayList<PedidoEstadoModel> listarTodos() {
        return pedidoEstadoService.listarHistorial();
    }

    @GetMapping("/{idpedidoestado}")
    public ResponseEntity<PedidoEstadoModel> buscarPorId(@PathVariable Integer idpedidoestado) {
        PedidoEstadoModel historial = pedidoEstadoService.listarHistorialPorId(idpedidoestado)
                .orElseThrow(() -> new NoSuchElementException("Registro de historial no encontrado."));

        return ResponseEntity.ok(historial);
    }

    @GetMapping("/pedido/{idpedido}")
    public ArrayList<PedidoEstadoModel> listarPorPedido(@PathVariable Integer idpedido) {
        return pedidoEstadoService.listarHistorialPorPedido(idpedido);
    }

    @PostMapping
    public ResponseEntity<PedidoEstadoModel> registrar(@RequestBody PedidoEstadoModel historial) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(pedidoEstadoService.registrarCambio(historial));
    }

}
