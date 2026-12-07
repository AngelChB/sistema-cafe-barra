package pe.edu.restaurante.backend_restaurante.models;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name="pedido_cancelacion")
public class PedidoCancelacionModel {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="idpedido",nullable=false)
    private PedidoModel pedido;

    @Column(name="activo",unique=true)
    private Integer activo;

    @Column(name="cliente",length=100)
    private String cliente;

    @Column(name="mesa")
    private Integer mesa;

    @Column(name="estado_anterior",length=40)
    private String estadoAnterior;

    @Column(name="estado",length=20)
    private String estado;

    @Column(name="motivo",length=500)
    private String motivo;

    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="solicitado_por",nullable=false)
    private UsuarioModel solicitadoPor;

    @Column(name="fecha")
    private LocalDateTime fecha;

    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="resuelto_por",nullable=true)
    private UsuarioModel resueltoPor;

    @Column(name="resuelto")
    private LocalDateTime resuelto;

    @Column(name="nota",length=500)
    private String nota;

    @Column(name="productos_json",columnDefinition="TEXT")
    private String productosJson;

    @Lob @Basic(fetch=FetchType.LAZY) @Column(name="evidencia",columnDefinition="MEDIUMBLOB")
    private byte[] evidencia;

    public PedidoCancelacionModel() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public PedidoModel getPedido() { return pedido; }
    public void setPedido(PedidoModel pedido) { this.pedido = pedido; }
    public Integer getActivo() { return activo; }
    public void setActivo(Integer activo) { this.activo = activo; }
    public String getCliente() { return cliente; }
    public void setCliente(String cliente) { this.cliente = cliente; }
    public Integer getMesa() { return mesa; }
    public void setMesa(Integer mesa) { this.mesa = mesa; }
    public String getEstadoAnterior() { return estadoAnterior; }
    public void setEstadoAnterior(String estadoAnterior) { this.estadoAnterior = estadoAnterior; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public String getMotivo() { return motivo; }
    public void setMotivo(String motivo) { this.motivo = motivo; }
    public UsuarioModel getSolicitadoPor() { return solicitadoPor; }
    public void setSolicitadoPor(UsuarioModel solicitadoPor) { this.solicitadoPor = solicitadoPor; }
    public LocalDateTime getFecha() { return fecha; }
    public void setFecha(LocalDateTime fecha) { this.fecha = fecha; }
    public UsuarioModel getResueltoPor() { return resueltoPor; }
    public void setResueltoPor(UsuarioModel resueltoPor) { this.resueltoPor = resueltoPor; }
    public LocalDateTime getResuelto() { return resuelto; }
    public void setResuelto(LocalDateTime resuelto) { this.resuelto = resuelto; }
    public String getNota() { return nota; }
    public void setNota(String nota) { this.nota = nota; }
    public String getProductosJson() { return productosJson; }
    public void setProductosJson(String productosJson) { this.productosJson = productosJson; }
    public byte[] getEvidencia() { return evidencia; }
    public void setEvidencia(byte[] evidencia) { this.evidencia = evidencia; }
}
