package pe.edu.restaurante.backend_restaurante.services;

import java.math.BigDecimal;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.restaurante.backend_restaurante.models.*;
import pe.edu.restaurante.backend_restaurante.repositories.*;
import pe.edu.restaurante.backend_restaurante.repositories.IzipayIntentoRepository.Intento;

/** Agrupa envíos de cocina independientes dentro de una misma atención de mesa. */
@Service
@Transactional(readOnly = true)
public class CuentaMesaService {
    private final IPedidoRepository pedidos;
    private final IPagoRepository pagos;
    private final IMesaRepository mesas;
    private final IzipayIntentoRepository intentos;
    private final CancelacionRepository cancelaciones;
    @PersistenceContext private EntityManager entidades;

    public CuentaMesaService(IPedidoRepository pedidos, IPagoRepository pagos, IMesaRepository mesas,
            IzipayIntentoRepository intentos, CancelacionRepository cancelaciones) {
        this.pedidos=pedidos; this.pagos=pagos; this.mesas=mesas;
        this.intentos=intentos; this.cancelaciones=cancelaciones;
    }

    public record EstadoCuenta(Integer cuenta, boolean clienteRegistrado) {}

    public EstadoCuenta consultar(Integer numero) {
        var mesa=mesas.findByNumero(numero).orElseThrow(()->new NoSuchElementException("La mesa no existe."));
        var abiertos=abiertos(mesa);
        return abiertos.isEmpty() ? new EstadoCuenta(null,false)
                : new EstadoCuenta(id(abiertos.getFirst()), propietario(abiertos.getFirst()).getCliente()!=null);
    }

    public List<PedidoModel> abiertos(MesaModel mesa) {
        return mesa==null ? List.of() : pedidos.buscarAbiertosDeMesa(mesa.getIdmesa());
    }

    public Optional<ClienteModel> clienteActivo(MesaModel mesa) {
        return abiertos(mesa).stream().findFirst().map(this::propietario).map(PedidoModel::getCliente);
    }

    public Integer id(PedidoModel pedido) {
        return pedido.getCuentaMesa()==null ? pedido.getIdpedido() : pedido.getCuentaMesa();
    }

    public PedidoModel propietario(PedidoModel pedido) {
        return pedido.getCuentaMesa()==null || pedido.getCuentaMesa().equals(pedido.getIdpedido()) ? pedido
                : pedidos.findById(pedido.getCuentaMesa()).orElseThrow(()->new IllegalStateException("No se encontró la cuenta de la mesa."));
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public void bloquearMesa(MesaModel mesa) {
        if(mesa!=null) mesas.findByIdForUpdate(mesa.getIdmesa())
                .orElseThrow(()->new NoSuchElementException("La mesa no existe."));
    }

    /** Todos los cambios de un pedido bloquean primero la mesa y luego el pedido. */
    @Transactional(propagation=Propagation.MANDATORY)
    public PedidoModel bloquearPedido(Integer idpedido) {
        var pedido=pedidos.findById(idpedido).orElseThrow(()->new NoSuchElementException("Pedido no encontrado."));
        bloquearMesa(pedido.getMesa());
        entidades.refresh(pedido,LockModeType.PESSIMISTIC_WRITE);
        return pedido;
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public void asociar(PedidoModel pedido) {
        if(pedido.getMesa()==null) return;
        bloquearMesa(pedido.getMesa());
        var abiertos=abiertos(pedido.getMesa());
        var primero=abiertos.isEmpty() ? pedido : abiertos.getFirst();
        var raiz=propietario(primero);
        if(raiz.getCliente()==null && pedido.getCliente()!=null) raiz.setCliente(pedido.getCliente());
        if(raiz.getCliente()!=null) pedido.setCliente(raiz.getCliente());
        pedido.setCuentaMesa(id(raiz));
        // Compatibilidad con pedidos abiertos anteriores a la migración.
        for(var anterior:abiertos) if(anterior.getCuentaMesa()==null) anterior.setCuentaMesa(id(raiz));
    }

    public List<PedidoModel> miembros(PedidoModel pedido) {
        if(pedido.getCuentaMesa()==null) return List.of(pedido);
        return pedidos.buscarPedidosDeCuenta(pedido.getCuentaMesa()).stream()
                .filter(p->!"CANCELADO".equalsIgnoreCase(p.getEstado().getNombre())).toList();
    }

    public BigDecimal total(PedidoModel pedido) {
        return miembros(pedido).stream().flatMap(p->p.getDetalles().stream())
                .map(d->d.getPrecioUnitario().multiply(BigDecimal.valueOf(d.getCantidad())))
                .reduce(BigDecimal.ZERO,BigDecimal::add);
    }

    public List<PagoModel> pagos(PedidoModel pedido) {
        return miembros(pedido).stream().flatMap(p->pagos.findByPedido_Idpedido(p.getIdpedido()).stream()).toList();
    }

    public Optional<Intento> intentoActivo(PedidoModel pedido) {
        return miembros(pedido).stream().map(p->intentos.activo(p.getIdpedido()))
                .flatMap(Optional::stream).findFirst();
    }

    public Optional<Intento> ultimoIntento(PedidoModel pedido) {
        var aprobado=pagos(pedido).stream().filter(p->"APROBADO".equalsIgnoreCase(p.getEstadoPago()))
                .findFirst().flatMap(p->intentos.porPago(p.getIdpago()));
        if(aprobado.isPresent()) return aprobado;
        var activo=intentoActivo(pedido);
        if(activo.isPresent()) return activo;
        return miembros(pedido).reversed().stream().map(p->intentos.ultimo(p.getIdpedido()))
                .flatMap(Optional::stream).findFirst();
    }

    public void exigirSinPagoEnCurso(PedidoModel pedido) {
        if(miembros(pedido).stream().anyMatch(p->intentos.hayPagoActivo(p.getIdpedido())))
            throw new IllegalStateException("La cuenta de esta mesa tiene un pago en proceso. Espera a que termine antes de modificarla.");
    }

    public void exigirCobrable(PedidoModel pedido) {
        var grupo=miembros(pedido);
        if(grupo.isEmpty() || grupo.stream().anyMatch(p->!"ENTREGADO".equalsIgnoreCase(p.getEstado().getNombre())))
            throw new IllegalStateException("Todos los pedidos de la cuenta deben estar entregados antes de cobrar la mesa.");
        if(!pagos(pedido).isEmpty()) throw new IllegalStateException("La cuenta ya tiene un pago registrado.");
        if(grupo.stream().anyMatch(p->cancelaciones.pendiente(p.getIdpedido())))
            throw new IllegalStateException("La cuenta tiene una cancelación pendiente de autorización.");
    }

    public boolean cobrable(PedidoModel pedido) {
        try { exigirCobrable(pedido); return true; }
        catch(IllegalStateException ex) { return false; }
    }
}
