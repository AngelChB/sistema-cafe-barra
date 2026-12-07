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

import pe.edu.restaurante.backend_restaurante.models.PagoModel;
import pe.edu.restaurante.backend_restaurante.services.PagoService;

@RestController
@RequestMapping("/pagos")
public class PagoController {

    @Autowired
    private PagoService pagoService;

    @GetMapping
    public ArrayList<PagoModel> listarTodos() {
        return pagoService.listarPagos();
    }

    @GetMapping("/{idpago}")
    public ResponseEntity<PagoModel> buscarPorId(@PathVariable Integer idpago) {
        PagoModel pago = pagoService.listarPagoPorId(idpago)
                .orElseThrow(() -> new NoSuchElementException("Pago no encontrado."));

        return ResponseEntity.ok(pago);
    }

    @GetMapping("/pedido/{idpedido}")
    public ArrayList<PagoModel> listarPorPedido(@PathVariable Integer idpedido) {
        return pagoService.listarPagosPorPedido(idpedido);
    }

    @PostMapping
    public ResponseEntity<PagoModel> nuevo(@RequestBody PagoModel pago) {
        return ResponseEntity.status(HttpStatus.CREATED).body(pagoService.nuevoPago(pago));
    }

}
