package pe.edu.restaurante.backend_restaurante.services;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.NoSuchElementException;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

import pe.edu.restaurante.backend_restaurante.repositories.IEstadoPedidoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IPagoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IPedidoEstadoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IPedidoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IUsuarioRepository;
import pe.edu.restaurante.backend_restaurante.dto.RegistroPagoCobranza;
import pe.edu.restaurante.backend_restaurante.dto.RegistroPagoCobranza.Confirmacion;
import pe.edu.restaurante.backend_restaurante.dto.RegistroPagoCobranza.Metodo;
import pe.edu.restaurante.backend_restaurante.models.PagoModel;
import pe.edu.restaurante.backend_restaurante.models.PedidoEstadoModel;
import pe.edu.restaurante.backend_restaurante.models.PedidoModel;
import pe.edu.restaurante.backend_restaurante.security.UsuarioPrincipal;

@Service
public class PagoService {
    @Autowired private CuentaMesaService cuentas;
    private Optional<PedidoModel> buscarParaActualizar(Integer id) {
        return cuentas==null ? pedidoRepository.findByIdForUpdate(id) : Optional.of(cuentas.bloquearPedido(id));
    }
    @org.springframework.beans.factory.annotation.Autowired private pe.edu.restaurante.backend_restaurante.repositories.CancelacionRepository cancelaciones;

    @Autowired
    private IPagoRepository pagoRepository;

    @Autowired
    private CajaService caja;

    @Autowired
    private IPedidoRepository pedidoRepository;

    @Autowired
    private IEstadoPedidoRepository estadoPedidoRepository;

    @Autowired
    private IPedidoEstadoRepository historialRepository;

    @Autowired
    private IUsuarioRepository usuarioRepository;

    @Autowired
    private MesaService mesaService;

    @Autowired
    private pe.edu.restaurante.backend_restaurante.repositories.IzipayIntentoRepository intentosIzipay;

    public ArrayList<PagoModel> listarPagos() {
        return new ArrayList<>(pagoRepository.findAll());
    }

    public Optional<PagoModel> listarPagoPorId(Integer idpago) {
        return pagoRepository.findById(idpago);
    }

    public ArrayList<PagoModel> listarPagosPorPedido(Integer idpedido) {
        if (!pedidoRepository.existsById(idpedido)) {
            throw new NoSuchElementException("Pedido no encontrado.");
        }

        return pagoRepository.findByPedido_Idpedido(idpedido);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PagoModel nuevoPago(PagoModel datos) {
        if(caja!=null)caja.exigirAbierta();
        if (datos.getPedido() == null || datos.getPedido().getIdpedido() == null) {
            throw new IllegalArgumentException("El pedido es obligatorio.");
        }

        PedidoModel pedido = buscarParaActualizar(datos.getPedido().getIdpedido())
                .orElseThrow(() -> new IllegalArgumentException("El pedido indicado no existe."));

        if (pedido.getEstado() != null && "CANCELADO".equalsIgnoreCase(pedido.getEstado().getNombre())) {
            throw new IllegalStateException("No se puede registrar un pago para un pedido cancelado.");
        }

        if (!esEntregado(pedido)) {
            throw new IllegalStateException("Solo se puede cobrar un pedido cuya entrega fue confirmada.");
        }

        if (datos.getMonto() == null || datos.getMonto().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("El monto del pago debe ser mayor que cero.");
        }

        if (datos.getMetodoPago() == null || datos.getMetodoPago().isBlank()) {
            throw new IllegalArgumentException("El método de pago es obligatorio.");
        }

        if (datos.getEstadoPago() == null || datos.getEstadoPago().isBlank()) {
            throw new IllegalArgumentException("El estado del pago es obligatorio.");
        }

        if (("IZIPAY".equalsIgnoreCase(datos.getMetodoPago().trim()) || "MIXTO".equalsIgnoreCase(datos.getMetodoPago().trim()))) {
            throw new IllegalArgumentException("Izipay requiere una confirmación verificada de la pasarela.");
        }
        validarSinPago(pedido.getIdpedido());
        if (esEntregado(pedido)) {
            BigDecimal total = totalCobrable(pedido);
            if (datos.getMonto().compareTo(total) != 0) {
                throw new IllegalArgumentException("El pago debe cubrir el total del pedido.");
            }
        }
        LocalDateTime fecha = datos.getFecha() != null ? datos.getFecha() : LocalDateTime.now();
        String estadoPago = datos.getEstadoPago().trim();
        if (esEntregado(pedido) && "APROBADO".equalsIgnoreCase(estadoPago)) {
            return guardarCobro(pedido, datos.getMonto(), datos.getMetodoPago().trim(), fecha);
        }
        return guardarPago(pedido, datos.getMonto(), datos.getMetodoPago().trim(), estadoPago, fecha);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Confirmacion registrarCobro(Integer idpedido, RegistroPagoCobranza datos) {
        if(caja!=null)caja.exigirAbierta();
        if (datos == null || datos.metodo() == null || datos.totalEsperado() == null) {
            throw new IllegalArgumentException("Indica el método de pago y el total del pedido.");
        }

        if ((datos.metodo() == Metodo.IZIPAY || datos.metodo() == Metodo.MIXTO)) {
            throw new IllegalArgumentException("Izipay requiere una confirmación verificada de la pasarela.");
        }

        PedidoModel pedido = buscarParaActualizar(idpedido)
                .orElseThrow(() -> new NoSuchElementException("Pedido no encontrado."));
        validarSinPago(idpedido);
        if (!esEntregado(pedido)) {
            throw new IllegalStateException("Solo se puede cobrar un pedido entregado.");
        }

        BigDecimal total = totalCobrable(pedido);
        if (total.compareTo(datos.totalEsperado()) != 0) {
            throw new IllegalStateException("El total del pedido cambió. Vuelve a abrir el detalle.");
        }

        BigDecimal vuelto = BigDecimal.ZERO;
        if (datos.metodo() == Metodo.EFECTIVO) {
            BigDecimal recibido = datos.montoRecibido();
            if (recibido == null || recibido.compareTo(total) < 0) {
                throw new IllegalArgumentException("El efectivo recibido debe cubrir el total.");
            }
            if (recibido.stripTrailingZeros().scale() > 2) {
                throw new IllegalArgumentException("El monto recibido admite hasta dos decimales.");
            }
            vuelto = recibido.subtract(total);
        } else if (datos.montoRecibido() != null) {
            throw new IllegalArgumentException("El monto recibido solo se indica para pagos en efectivo.");
        }

        PagoModel pago = guardarCobro(pedido, total, datos.metodo().name(), LocalDateTime.now());
        return new Confirmacion(pago.getIdpago(), idpedido, datos.metodo(), total, vuelto);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Confirmacion registrarCobroIzipay(Integer idpedido, BigDecimal monto, Integer autorId) {
        if(caja!=null)caja.exigirAbierta();
        PedidoModel pedido=buscarParaActualizar(idpedido)
                .orElseThrow(() -> new NoSuchElementException("Pedido no encontrado."));
        if(cuentas!=null) cuentas.exigirCobrable(pedido);
        if (pagoRepository.existsByPedido_Idpedido(idpedido) || !esEntregado(pedido)
                || totalCobrable(pedido).compareTo(monto)!=0) {
            throw new IllegalStateException("El pedido requiere revisión en Caja antes de registrar este pago.");
        }
        var pago=guardarCobro(pedido,monto,"IZIPAY",LocalDateTime.now(),autorId);
        return new Confirmacion(pago.getIdpago(),idpedido,Metodo.IZIPAY,monto,BigDecimal.ZERO);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Confirmacion registrarCobroMixto(Integer idpedido,BigDecimal izipay,BigDecimal efectivo,BigDecimal recibido,Integer autorId) {
        if(caja!=null)caja.exigirAbierta();
        PedidoModel pedido=buscarParaActualizar(idpedido).orElseThrow();
        if(cuentas!=null) cuentas.exigirCobrable(pedido);
        if (autorId==null || efectivo.signum()<=0 || izipay.signum()<=0 || recibido.compareTo(efectivo)<0
                || pagoRepository.existsByPedido_Idpedido(idpedido) || !esEntregado(pedido)
                || totalCobrable(pedido).compareTo(efectivo.add(izipay))!=0)
            throw new IllegalStateException("El pago mixto requiere revisión en Caja.");
        var pago=guardarCobro(pedido,efectivo.add(izipay),"MIXTO",LocalDateTime.now(),autorId);
        return new Confirmacion(pago.getIdpago(),idpedido,Metodo.MIXTO,pago.getMonto(),recibido.subtract(efectivo),efectivo,izipay);
    }

    private PagoModel guardarCobro(PedidoModel pedido, BigDecimal total, String metodo, LocalDateTime fecha) {
        UsuarioPrincipal autor=UsuarioPrincipal.actual();
        return guardarCobro(pedido,total,metodo,fecha,autor==null ? null : autor.getIdusuario());
    }

    private PagoModel guardarCobro(PedidoModel pedido, BigDecimal total, String metodo, LocalDateTime fecha, Integer autorId) {
        var pagado = estadoPedidoRepository.findByNombreIgnoreCase("PAGADO")
                .orElseThrow(() -> new IllegalStateException("Falta configurar el estado PAGADO del pedido."));

        mesaService.bloquearMesas(pedido.getMesa());
        PagoModel pago = guardarPago(pedido, total, metodo, "APROBADO", fecha);
        if(caja!=null)caja.registrar(pago);
        var grupo=cuentas==null ? java.util.List.of(pedido) : cuentas.miembros(pedido);
        for(var integrante:grupo) {
            integrante.setEstado(pagado);
            var historial = new PedidoEstadoModel();
            historial.setPedido(integrante);
            historial.setEstado(pagado);
            historial.setFecha(fecha);
            if(autorId!=null) historial.setUsuario(usuarioRepository.getReferenceById(autorId));
            historialRepository.save(historial);
        }
        mesaService.actualizarOcupacion(pedido.getMesa());
        return pago;
    }

    private BigDecimal totalCobrable(PedidoModel pedido) {
        BigDecimal total = cuentas!=null ? cuentas.total(pedido) : pedido.getDetalles().stream()
                .map(detalle -> detalle.getPrecioUnitario().multiply(BigDecimal.valueOf(detalle.getCantidad())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.signum() <= 0 || total.compareTo(new BigDecimal("99999999.99")) > 0) {
            throw new IllegalStateException("El total del pedido está fuera del rango de cobro.");
        }
        return total;
    }

    private boolean esEntregado(PedidoModel pedido) {
        return pedido.getEstado() != null && pedido.getEstado().getNombre() != null
                && "ENTREGADO".equalsIgnoreCase(pedido.getEstado().getNombre().trim());
    }

    private void validarSinPago(Integer idpedido) {
        if(cuentas!=null) {
            var pedido=pedidoRepository.findById(idpedido).orElseThrow();
            cuentas.exigirCobrable(pedido);
            cuentas.exigirSinPagoEnCurso(pedido);
        }
            if (cancelaciones != null && cancelaciones.pendiente(idpedido)) throw new IllegalStateException("El pedido tiene una cancelación pendiente de autorización.");
        if (intentosIzipay != null && intentosIzipay.hayPagoActivo(idpedido)) {
            throw new IllegalStateException("Hay un pago con Izipay en proceso. Verifica su resultado antes de registrar otro pago.");
        }
        if (pagoRepository.existsByPedido_Idpedido(idpedido)) {
            throw new IllegalStateException("El pedido ya tiene un pago registrado.");
        }
    }

    private PagoModel guardarPago(PedidoModel pedido, BigDecimal monto, String metodo, String estado,
            LocalDateTime fecha) {
        PagoModel pago = new PagoModel();
        pago.setPedido(pedido);
        pago.setFecha(caja!=null ? LocalDateTime.now() : fecha);
        pago.setMonto(monto);
        pago.setMetodoPago(metodo);
        pago.setEstadoPago(estado);

        return pagoRepository.save(pago);
    }

}
