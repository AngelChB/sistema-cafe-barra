package pe.edu.restaurante.backend_restaurante.services;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.edu.restaurante.backend_restaurante.repositories.IPagoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IPedidoRepository;
import pe.edu.restaurante.backend_restaurante.dto.ComprobanteInterno;
import pe.edu.restaurante.backend_restaurante.dto.PagoResumenCobranza;
import pe.edu.restaurante.backend_restaurante.dto.PedidoCobranza;
import pe.edu.restaurante.backend_restaurante.dto.PedidoCobranza.Detalle;
import pe.edu.restaurante.backend_restaurante.dto.PedidoCobranza.Linea;
import pe.edu.restaurante.backend_restaurante.models.DetallePedidoModel;
import pe.edu.restaurante.backend_restaurante.models.PedidoModel;

@Service
@Transactional(readOnly = true)
public class CobranzaService {
    @org.springframework.beans.factory.annotation.Autowired private CuentaMesaService cuentas;

    private final IPedidoRepository pedidos;

    @org.springframework.beans.factory.annotation.Autowired
    private pe.edu.restaurante.backend_restaurante.repositories.IzipayIntentoRepository intentos;
    private final IPagoRepository pagos;

    private final ProductoService productos;

    public CobranzaService(IPedidoRepository pedidos, IPagoRepository pagos, ProductoService productos) {
        this.pedidos = pedidos;
        this.pagos = pagos;
        this.productos = productos;
    }

    public List<PedidoCobranza> listarPendientes() {
        if(cuentas==null) return pedidos.listarPendientesDeCobranza();
        var unicas=new java.util.LinkedHashMap<Integer,PedidoCobranza>();
        for(var resumen:pedidos.listarPendientesDeCobranza()) {
            var pedido=pedidos.findById(resumen.idpedido()).orElseThrow();
            if(cuentas.cobrable(pedido)) {
                var detalle=construirDetalle(pedido);
                unicas.putIfAbsent(cuentas.id(pedido),detalle.pedido());
            }
        }
        return List.copyOf(unicas.values());
    }

    public List<PagoResumenCobranza> listarPagados() {
        var lista=pagos.listarAprobadosParaCobranza();
        if(cuentas==null) return lista;
        return lista.stream().map(pago->{
            var propietario=cuentas.propietario(pedidos.findById(pago.idpedido()).orElseThrow());
            return new PagoResumenCobranza(pago.idpago(),pago.idpedido(),pago.fechaPago(),
                    propietario.getCliente()==null ? null : propietario.getCliente().getNombre(),
                    pago.mesa(),pago.metodoPago(),pago.totalPagado(),pago.cuenta());
        }).toList();
    }

    public Detalle consultarPendiente(Integer idpedido) {
        PedidoModel pedido = pedidos.buscarPendienteDeCobranza(idpedido)
                .orElseThrow(() -> new NoSuchElementException("El pedido ya no está pendiente de cobro."));

        if(cuentas!=null) cuentas.exigirCobrable(pedido);
        return construirDetalle(pedido);
    }

    public ComprobanteInterno consultarComprobante(Integer idpedido, Integer idpago) {
        var pago = pagos.findById(idpago)
                .filter(registrado -> idpedido.equals(registrado.getIdpedido())
                        && "APROBADO".equalsIgnoreCase(registrado.getEstadoPago()))
                .orElseThrow(() -> new NoSuchElementException("No se encontró un pago aprobado para este pedido."));

        var reparto=intentos==null ? null : intentos.porPago(pago.getIdpago()).orElse(null);
        if (reparto!=null && "MIXTO".equals(pago.getMetodoPago())) return new ComprobanteInterno(pago.getIdpago(),pago.getFecha(),pago.getMetodoPago(),
                pago.getMonto(),construirDetalle(pago.getPedido()),reparto.efectivo(),reparto.monto(),reparto.vuelto());
        return new ComprobanteInterno(pago.getIdpago(), pago.getFecha(), pago.getMetodoPago(),
                pago.getMonto(), construirDetalle(pago.getPedido()));
    }

    private Detalle construirDetalle(PedidoModel pedido) {
        var grupo=cuentas==null ? List.of(pedido) : cuentas.miembros(pedido);
        var detalles=grupo.stream().flatMap(p->p.getDetalles().stream()).toList();
        productos.cargarImagenes(detalles.stream()
                .map(DetallePedidoModel::getProducto)
                .distinct()
                .toList());

        List<Linea> lineas = detalles.stream()
                .sorted(Comparator.comparing(DetallePedidoModel::getIddetalle))
                .map(detalle -> new Linea(detalle.getIddetalle(), detalle.getProducto().getNombre(),
                        detalle.getCantidad(), detalle.getPrecioUnitario(),
                        detalle.getPrecioUnitario().multiply(BigDecimal.valueOf(detalle.getCantidad())),
                        detalle.getObservacion(), detalle.getProducto().getUrlimg()))
                .toList();

        BigDecimal total = lineas.stream().map(Linea::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        var propietario=cuentas==null ? pedido : cuentas.propietario(pedido);
        var resumen = new PedidoCobranza(pedido.getIdpedido(), propietario.getFecha(),
                propietario.getCliente() == null ? null : propietario.getCliente().getNombre(),
                pedido.getMesa() == null ? null : pedido.getMesa().getNumero(),
                pedido.getOrigenPedido(), total, pedido.getCuentaMesa(), grupo.stream().map(PedidoModel::getIdpedido).toList());
        return new Detalle(resumen, lineas);
    }
}
