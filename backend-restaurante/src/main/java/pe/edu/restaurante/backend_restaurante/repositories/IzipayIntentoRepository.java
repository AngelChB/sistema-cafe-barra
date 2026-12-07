package pe.edu.restaurante.backend_restaurante.repositories;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.restaurante.backend_restaurante.models.*;

@Repository
@Transactional
public class IzipayIntentoRepository {
    private final IIzipayIntentoJpaRepository repo;
    private final EntityManager em;
    public IzipayIntentoRepository(IIzipayIntentoJpaRepository repo, EntityManager em) {
        this.repo=repo; this.em=em;
    }
    public record Intento(String id, int idpedido, String transaccion, String orden, BigDecimal monto,
            String estado, String comercio, boolean sandbox, Integer idusuario, Integer idpago,
            String referencia, LocalDateTime creado, BigDecimal efectivo, BigDecimal recibido) {
        public Intento(String id,int idpedido,String transaccion,String orden,BigDecimal monto,String estado,
                String comercio,boolean sandbox,Integer idusuario,Integer idpago,String referencia,LocalDateTime creado) {
            this(id,idpedido,transaccion,orden,monto,estado,comercio,sandbox,idusuario,idpago,referencia,creado,BigDecimal.ZERO,BigDecimal.ZERO);
        }
        public BigDecimal total() { return monto.add(efectivo); }
        public BigDecimal vuelto() { return efectivo.signum()>0 ? recibido.subtract(efectivo) : BigDecimal.ZERO; }
    }


    private Intento datos(IzipayIntentoModel i) {
        return new Intento(i.getId(),i.getPedido().getIdpedido(),i.getTransaccion(),i.getOrden(),i.getMonto(),
            i.getEstado(),i.getComercio(),i.getSandbox(),i.getUsuario()==null?null:i.getUsuario().getIdusuario(),
            i.getPago()==null?null:i.getPago().getIdpago(),i.getReferencia(),i.getCreado(),i.getEfectivo(),i.getRecibido());
    }
    public boolean hayPagoActivo(int pedido) { return activo(pedido).isPresent(); }
    public Optional<Intento> activo(int pedido) { return repo.findByActivo(pedido).map(this::datos); }
    public Optional<Intento> ultimo(int pedido) { return repo.findTopByPedido_IdpedidoOrderByCreadoDescIdDesc(pedido).map(this::datos); }
    public Optional<Intento> buscar(String id) { return repo.findById(id).map(this::datos); }
    public Optional<Intento> porTransaccion(String id) { return repo.findByTransaccion(id).map(this::datos); }
    public Optional<Intento> porPago(int pago) { return repo.findByPago_Idpago(pago).map(this::datos); }
    public void insertar(Intento i) {
        var m=new IzipayIntentoModel();m.setId(i.id());m.setPedido(em.getReference(PedidoModel.class,i.idpedido()));
        m.setActivo(i.idpedido());m.setTransaccion(i.transaccion());m.setOrden(i.orden());m.setMonto(i.monto());
        m.setEfectivo(i.efectivo());m.setRecibido(i.recibido());m.setEstado("CREANDO");m.setComercio(i.comercio());
        m.setSandbox(i.sandbox());m.setUsuario(i.idusuario()==null?null:em.getReference(UsuarioModel.class,i.idusuario()));
        m.setCreado(i.creado());repo.saveAndFlush(m);
    }
    private IzipayIntentoModel bloquear(String id) {
        return repo.bloquear(id).orElseThrow(()->new java.util.NoSuchElementException("Intento Izipay no encontrado."));
    }
    public void preparado(String id) {
        var m=bloquear(id);if("CREANDO".equals(m.getEstado()))m.setEstado("PENDIENTE");
    }
    public void errorInicio(String id) {
        var m=bloquear(id);if("CREANDO".equals(m.getEstado())){m.setEstado("ERROR");m.setActivo(null);}
    }
    public void rechazado(String id) {
        var m=bloquear(id);if(java.util.Set.of("CREANDO","PENDIENTE").contains(m.getEstado())){m.setEstado("RECHAZADO");m.setActivo(null);}
    }
    public void aprobado(String id,int pago,String referencia) {
        var m=bloquear(id);m.setEstado("APROBADO");m.setActivo(null);m.setPago(em.getReference(PagoModel.class,pago));m.setReferencia(referencia);
    }
}
