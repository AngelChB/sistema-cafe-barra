package pe.edu.restaurante.backend_restaurante.controllers;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import pe.edu.restaurante.backend_restaurante.dto.ComprobanteInterno;
import pe.edu.restaurante.backend_restaurante.dto.PagoResumenCobranza;
import pe.edu.restaurante.backend_restaurante.dto.PedidoCobranza;
import pe.edu.restaurante.backend_restaurante.dto.RegistroPagoCobranza;
import pe.edu.restaurante.backend_restaurante.services.CobranzaService;
import pe.edu.restaurante.backend_restaurante.services.PagoService;

@RestController
@RequestMapping("/cobranza")
public class CobranzaController {

    private final CobranzaService cobranza;

    private final PagoService pagos;

    public CobranzaController(CobranzaService cobranza, PagoService pagos) {
        this.cobranza = cobranza;
        this.pagos = pagos;
    }

    @GetMapping("/pendientes")
    public List<PedidoCobranza> listarPendientes() {
        return cobranza.listarPendientes();
    }

    @GetMapping("/pagados")
    public List<PagoResumenCobranza> listarPagados() {
        return cobranza.listarPagados();
    }

    @GetMapping("/pendientes/{idpedido}")
    public PedidoCobranza.Detalle consultarPendiente(@PathVariable Integer idpedido) {
        return cobranza.consultarPendiente(idpedido);
    }

    @GetMapping("/pedidos/{idpedido}/pagos/{idpago}/comprobante")
    public ComprobanteInterno consultarComprobante(@PathVariable Integer idpedido, @PathVariable Integer idpago) {
        return cobranza.consultarComprobante(idpedido, idpago);
    }

    @PostMapping("/pendientes/{idpedido}/pago")
    @ResponseStatus(HttpStatus.CREATED)
    public RegistroPagoCobranza.Confirmacion registrarPago(@PathVariable Integer idpedido,
            @RequestBody RegistroPagoCobranza datos) {
        return pagos.registrarCobro(idpedido, datos);
    }
}
