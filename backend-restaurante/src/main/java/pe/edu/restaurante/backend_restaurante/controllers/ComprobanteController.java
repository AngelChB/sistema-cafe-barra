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

import pe.edu.restaurante.backend_restaurante.models.ComprobanteModel;
import pe.edu.restaurante.backend_restaurante.services.ComprobanteService;

@RestController
@RequestMapping("/comprobantes")
public class ComprobanteController {

    @Autowired
    private ComprobanteService comprobanteService;

    @GetMapping
    public ArrayList<ComprobanteModel> listarTodos() {
        return comprobanteService.listarComprobantes();
    }

    @GetMapping("/{idcomprobante}")
    public ResponseEntity<ComprobanteModel> buscarPorId(@PathVariable Integer idcomprobante) {
        ComprobanteModel comprobante = comprobanteService.listarComprobantePorId(idcomprobante)
                .orElseThrow(() -> new NoSuchElementException("Comprobante no encontrado."));

        return ResponseEntity.ok(comprobante);
    }

    @GetMapping("/pedido/{idpedido}")
    public ArrayList<ComprobanteModel> listarPorPedido(@PathVariable Integer idpedido) {
        return comprobanteService.listarComprobantesPorPedido(idpedido);
    }

    @PostMapping
    public ResponseEntity<ComprobanteModel> nuevo(@RequestBody ComprobanteModel comprobante) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(comprobanteService.nuevoComprobante(comprobante));
    }

}
