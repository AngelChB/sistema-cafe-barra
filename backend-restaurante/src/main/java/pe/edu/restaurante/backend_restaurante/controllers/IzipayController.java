package pe.edu.restaurante.backend_restaurante.controllers;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pe.edu.restaurante.backend_restaurante.dto.IzipayDatos.*;
import pe.edu.restaurante.backend_restaurante.services.IzipayService;
import pe.edu.restaurante.backend_restaurante.services.SeguimientoQrService;

@RestController
public class IzipayController {
    private final IzipayService izipay;
    private final SeguimientoQrService propios;
    public IzipayController(IzipayService izipay, SeguimientoQrService propios) { this.izipay=izipay; this.propios=propios; }

    @GetMapping("/cobranza/pedidos/{idpedido}/izipay")
    public ResponseEntity<Estado> interno(@PathVariable int idpedido) { return sinCache(izipay.estado(idpedido)); }
    @PostMapping("/cobranza/pedidos/{idpedido}/izipay/iniciar")
    public ResponseEntity<Sesion> iniciar(@PathVariable int idpedido,@RequestBody Inicio datos) { return sinCache(izipay.iniciar(idpedido,datos)); }
    @PostMapping("/cobranza/pedidos/{idpedido}/izipay/resultado")
    public ResponseEntity<Estado> resultado(@PathVariable int idpedido,@RequestBody Resultado datos) { return sinCache(izipay.confirmar(idpedido,datos)); }
    @PostMapping("/cobranza/pedidos/{idpedido}/izipay/verificar")
    public ResponseEntity<Estado> verificar(@PathVariable int idpedido) { return sinCache(izipay.verificar(idpedido)); }

    @GetMapping("/carta-publica/{mesa}/pedidos/{idpedido}/izipay")
    public ResponseEntity<Estado> publico(@PathVariable int mesa,@PathVariable int idpedido,HttpServletRequest r) {
        comprobar(mesa,idpedido,r); return sinCache(izipay.estado(idpedido));
    }
    @PostMapping("/carta-publica/{mesa}/pedidos/{idpedido}/izipay/iniciar")
    public ResponseEntity<Sesion> iniciarPublico(@PathVariable int mesa,@PathVariable int idpedido,
            @RequestBody Inicio datos,HttpServletRequest r) {
        comprobar(mesa,idpedido,r);
        if (datos.efectivo()!=null && datos.efectivo().signum()!=0 || datos.recibido()!=null && datos.recibido().signum()!=0 || Boolean.TRUE.equals(datos.efectivoConfirmado()))
            throw new org.springframework.security.access.AccessDeniedException("El pago mixto se realiza desde Caja.");
        return sinCache(izipay.iniciar(idpedido,datos));
    }
    @PostMapping("/carta-publica/{mesa}/pedidos/{idpedido}/izipay/resultado")
    public ResponseEntity<Estado> resultadoPublico(@PathVariable int mesa,@PathVariable int idpedido,
            @RequestBody Resultado datos,HttpServletRequest r) {
        comprobar(mesa,idpedido,r); return sinCache(izipay.confirmar(idpedido,datos));
    }
    @PostMapping("/carta-publica/{mesa}/pedidos/{idpedido}/izipay/verificar")
    public ResponseEntity<Estado> verificarPublico(@PathVariable int mesa,@PathVariable int idpedido,HttpServletRequest r) {
        comprobar(mesa,idpedido,r); return sinCache(izipay.verificar(idpedido));
    }
    private void comprobar(int mesa,int pedido,HttpServletRequest r) { propios.consultar(mesa,pedido,r.getSession(false)); }

    @PostMapping("/pagos-izipay/notificaciones")
    public ResponseEntity<Void> notificacion(@RequestBody Resultado datos,
            @RequestHeader(value="transactionId",required=false) String transaccion) {
        if (transaccion!=null && datos.transactionId()!=null && !transaccion.equals(datos.transactionId()))
            throw new IllegalArgumentException("Transacción inconsistente.");
        izipay.confirmar(null,new Resultado(datos.payloadHttp(),datos.signature(),transaccion!=null ? transaccion : datos.transactionId()));
        return ResponseEntity.noContent().build();
    }
    private <T> ResponseEntity<T> sinCache(T datos) { return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(datos); }
}
