package pe.edu.restaurante.backend_restaurante.controllers;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import pe.edu.restaurante.backend_restaurante.models.PedidoModel;
import pe.edu.restaurante.backend_restaurante.services.CancelacionService;
import pe.edu.restaurante.backend_restaurante.dto.CancelacionDatos.Registro;
import pe.edu.restaurante.backend_restaurante.dto.CancelacionDatos.Solicitud;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.RequestParam;
import pe.edu.restaurante.backend_restaurante.services.PedidoService;
import pe.edu.restaurante.backend_restaurante.security.UsuarioPrincipal;

@RestController
@RequestMapping("/pedidos")
public class PedidoController {

    @Autowired
    private PedidoService pedidoService;

    @Autowired private CancelacionService cancelaciones;

    @GetMapping
    public ArrayList<PedidoModel> listarTodos() {
        return pedidoService.listarPedidos();
    }

    @GetMapping("/por-confirmar")
    public List<PedidoModel> solicitudesQr() {
        return pedidoService.listarSolicitudesQr();
    }

    @PutMapping("/{idpedido}/confirmar-qr")
    public ResponseEntity<Void> confirmarQr(@PathVariable Integer idpedido) {
        pedidoService.confirmarSolicitudQr(idpedido);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{idpedido}")
    public ResponseEntity<PedidoModel> buscarPorId(@PathVariable Integer idpedido) {
        PedidoModel pedido = pedidoService.listarPedidoPorId(idpedido)
                .orElseThrow(() -> new NoSuchElementException("Pedido no encontrado."));

        return ResponseEntity.ok(pedido);
    }

    @PostMapping
    public ResponseEntity<PedidoModel> nuevo(@RequestBody PedidoModel pedido,
            @AuthenticationPrincipal UsuarioPrincipal usuario) {
        return ResponseEntity.status(HttpStatus.CREATED).body(pedidoService.nuevoPedido(pedido, !usuario.getRoles().contains("ADMINISTRADOR")));
    }

    @PutMapping("/{idpedido}")
    public ResponseEntity<PedidoModel> actualizar(
            @PathVariable Integer idpedido,
            @RequestBody PedidoModel datos) {

        return ResponseEntity.ok(pedidoService.actualizarPedido(idpedido, datos));
    }

    @PutMapping("/{idpedido}/estado-cocina")
    public ResponseEntity<PedidoModel> actualizarEstadoCocina(
            @PathVariable Integer idpedido, @RequestBody CambioEstadoCocina cambio) {
        return ResponseEntity.ok(pedidoService.actualizarEstadoCocina(idpedido, cambio.idestado()));
    }

    @PutMapping("/{idpedido}/entregar")
    public ResponseEntity<PedidoModel> confirmarEntrega(@PathVariable Integer idpedido) {
        return ResponseEntity.ok(pedidoService.confirmarEntrega(idpedido));
    }

    public record CambioEstadoCocina(Integer idestado) {
    }

    @PutMapping(value="/{idpedido}/cancelar", consumes="application/json")
    public Registro cancelar(@PathVariable Integer idpedido,
            @RequestBody Solicitud datos) {
        return cancelaciones.solicitar(idpedido, datos.motivo(), null);
    }

    @PutMapping(value="/{idpedido}/cancelar", consumes="multipart/form-data")
    public Registro cancelarConFoto(@PathVariable Integer idpedido,
            @RequestParam String motivo,
            @RequestParam(required=false) MultipartFile foto) {
        return cancelaciones.solicitar(idpedido, motivo, foto);
    }

    @DeleteMapping("/{idpedido}")
    public ResponseEntity<Void> eliminar(@PathVariable Integer idpedido) {
        pedidoService.eliminarPedido(idpedido);
        return ResponseEntity.noContent().build();
    }

}

