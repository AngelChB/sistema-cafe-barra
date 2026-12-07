package pe.edu.restaurante.backend_restaurante.controllers;

import java.util.List;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.CacheControl;
import pe.edu.restaurante.backend_restaurante.dto.ConsultaDni;
import pe.edu.restaurante.backend_restaurante.dto.ResultadoDni;
import pe.edu.restaurante.backend_restaurante.services.DniService;
import pe.edu.restaurante.backend_restaurante.services.SeguimientoQrService;
import pe.edu.restaurante.backend_restaurante.dto.EstadoPedidoQr;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import pe.edu.restaurante.backend_restaurante.services.RegistroQrService;
import pe.edu.restaurante.backend_restaurante.dto.PedidoClienteQr;

import pe.edu.restaurante.backend_restaurante.dto.SolicitudPedidoQr;

import org.springframework.core.io.FileSystemResource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import pe.edu.restaurante.backend_restaurante.repositories.IMesaRepository;
import pe.edu.restaurante.backend_restaurante.services.FotoProductoService;
import pe.edu.restaurante.backend_restaurante.services.ProductoService;
import pe.edu.restaurante.backend_restaurante.models.ProductoModel;

@RestController
@RequestMapping("/carta-publica")
public class CartaController {
    @org.springframework.beans.factory.annotation.Autowired private pe.edu.restaurante.backend_restaurante.services.CuentaMesaService cuentas;
    private final IMesaRepository mesas;
    private final ProductoService productos;
    private final FotoProductoService fotos;

    private final RegistroQrService registroQr;
    private final DniService dniService;
    private final SeguimientoQrService seguimientoQr;

    public CartaController(IMesaRepository mesas, ProductoService productos, FotoProductoService fotos, RegistroQrService registroQr, DniService dniService, SeguimientoQrService seguimientoQr) {
        this.mesas = mesas;
        this.productos = productos;
        this.fotos = fotos;
        this.registroQr = registroQr;
        this.dniService = dniService;
        this.seguimientoQr = seguimientoQr;
    }

    @GetMapping("/{numero:[0-9]+}")
    public ResponseEntity<Carta> consultar(@PathVariable Integer numero) {
        if (!mesas.existsByNumero(numero)) {
            return ResponseEntity.notFound().build();
        }
        var disponibles = productos.listarProductos().stream()
                .filter(producto -> Boolean.TRUE.equals(producto.getDisponible()))
                .peek(this::resolverFoto)
                .toList();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new Carta(numero, disponibles, cuentas==null ? null : cuentas.consultar(numero)));
    }

    @PostMapping("/{numero:[0-9]+}/consulta-dni")
    public ResponseEntity<ResultadoDni.NombrePublico> consultarDni(
            @PathVariable Integer numero,
            @RequestBody ConsultaDni solicitud,
            HttpSession sesion) {
        if (!mesas.existsByNumero(numero)) return ResponseEntity.notFound().build();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(dniService.consultar(solicitud.dni(), sesion).publico());
    }

    @GetMapping("/csrf")
    public ResponseEntity<Void> csrf(HttpServletRequest peticion) {
        peticion.getSession();
        if (peticion.getAttribute(CsrfToken.class.getName()) instanceof CsrfToken token) {
            token.getToken();
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{numero:[0-9]+}/pedidos")
    public ResponseEntity<PedidoRegistrado> registrar(@PathVariable Integer numero,
            @RequestBody SolicitudPedidoQr solicitud, HttpSession sesion,
            @RequestHeader(value = "Idempotency-Key", required = false) String claveEnvio) {
        var resultado = registroQr.registrar(numero, solicitud, claveEnvio, sesion);
        return ResponseEntity.status(resultado.repetido() ? HttpStatus.OK : HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore()).body(new PedidoRegistrado(resultado.idpedido()));
    }

    @GetMapping("/{numero:[0-9]+}/mis-pedidos")
    public ResponseEntity<List<PedidoClienteQr>> misPedidos(@PathVariable Integer numero, HttpServletRequest peticion) {
        if (!mesas.existsByNumero(numero)) return ResponseEntity.notFound().build();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(seguimientoQr.listarPropios(numero, peticion.getSession(false)));
    }

    @GetMapping("/{numero:[0-9]+}/pedidos/{idpedido:[0-9]+}/estado")
    public ResponseEntity<EstadoPedidoQr> estado(@PathVariable Integer numero, @PathVariable Integer idpedido,
            HttpServletRequest peticion) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(seguimientoQr.consultar(numero, idpedido, peticion.getSession(false)));
    }

    public record PedidoRegistrado(Integer idpedido) {}

    @GetMapping("/fotos/{archivo}")
    public ResponseEntity<FileSystemResource> foto(@PathVariable String archivo) {
        return fotos.consultar(archivo);
    }

    private void resolverFoto(ProductoModel producto) {
        String ruta = producto.getUrlimg();
        if (ruta != null && ruta.startsWith("/productos/fotos/")) {
            producto.setUrlimg(ruta.replace("/productos/fotos/", "/carta-publica/fotos/"));
        }
    }

    @GetMapping("/{numero:[0-9]+}/cuenta")
    public ResponseEntity<pe.edu.restaurante.backend_restaurante.services.CuentaMesaService.EstadoCuenta> cuenta(@PathVariable Integer numero) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(cuentas.consultar(numero));
    }

    public record Carta(Integer mesa, List<ProductoModel> productos,
            pe.edu.restaurante.backend_restaurante.services.CuentaMesaService.EstadoCuenta cuenta) {
        public Carta(Integer mesa,List<ProductoModel> productos) { this(mesa,productos,null); }
    }
}

