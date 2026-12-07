package pe.edu.restaurante.backend_restaurante.models;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name="izipay_intento",uniqueConstraints=@UniqueConstraint(columnNames={"sandbox","comercio","referencia"}))
@org.hibernate.annotations.Check(name="chk_izipay_importes",constraints="monto > 0 and efectivo >= 0 and recibido >= 0")
public class IzipayIntentoModel {
    @Id @Column(name="id",length=32,columnDefinition="CHAR(32)")
    private String id;

    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="idpedido",nullable=false)
    private PedidoModel pedido;

    @Column(name="activo",unique=true)
    private Integer activo;

    @Column(name="transaccion",length=40,unique=true)
    private String transaccion;

    @Column(name="orden",length=15,unique=true)
    private String orden;

    @Column(name="monto",precision=10,scale=2,nullable=false)
    private BigDecimal monto;

    @Column(name="efectivo",precision=10,scale=2,nullable=false)
    private BigDecimal efectivo;

    @Column(name="recibido",precision=10,scale=2,nullable=false)
    private BigDecimal recibido;

    @Column(name="estado",length=20)
    private String estado;

    @Column(name="comercio",length=15)
    private String comercio;

    @Column(name="sandbox")
    private Boolean sandbox;

    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="idusuario",nullable=true)
    private UsuarioModel usuario;

    @OneToOne(fetch=FetchType.LAZY) @JoinColumn(name="idpago",nullable=true)
    private PagoModel pago;

    @Column(name="referencia",length=100)
    private String referencia;

    @Column(name="creado")
    private LocalDateTime creado;

    public IzipayIntentoModel() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public PedidoModel getPedido() { return pedido; }
    public void setPedido(PedidoModel pedido) { this.pedido = pedido; }
    public Integer getActivo() { return activo; }
    public void setActivo(Integer activo) { this.activo = activo; }
    public String getTransaccion() { return transaccion; }
    public void setTransaccion(String transaccion) { this.transaccion = transaccion; }
    public String getOrden() { return orden; }
    public void setOrden(String orden) { this.orden = orden; }
    public BigDecimal getMonto() { return monto; }
    public void setMonto(BigDecimal monto) { this.monto = monto; }
    public BigDecimal getEfectivo() { return efectivo; }
    public void setEfectivo(BigDecimal efectivo) { this.efectivo = efectivo; }
    public BigDecimal getRecibido() { return recibido; }
    public void setRecibido(BigDecimal recibido) { this.recibido = recibido; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public String getComercio() { return comercio; }
    public void setComercio(String comercio) { this.comercio = comercio; }
    public Boolean getSandbox() { return sandbox; }
    public void setSandbox(Boolean sandbox) { this.sandbox = sandbox; }
    public UsuarioModel getUsuario() { return usuario; }
    public void setUsuario(UsuarioModel usuario) { this.usuario = usuario; }
    public PagoModel getPago() { return pago; }
    public void setPago(PagoModel pago) { this.pago = pago; }
    public String getReferencia() { return referencia; }
    public void setReferencia(String referencia) { this.referencia = referencia; }
    public LocalDateTime getCreado() { return creado; }
    public void setCreado(LocalDateTime creado) { this.creado = creado; }
}
