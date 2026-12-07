package pe.edu.restaurante.backend_restaurante.models;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "pedido_estado")
public class PedidoEstadoModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "idpedidoestado")
    private Integer idpedidoestado;

    @Column(name = "fecha", nullable = false)
    private LocalDateTime fecha;

    @ManyToOne
    @JoinColumn(name = "idestado", nullable = false)
    private EstadoPedidoModel estado;

    @ManyToOne
    @JoinColumn(name = "idpedido", nullable = false)
    private PedidoModel pedido;

    @ManyToOne
    @JoinColumn(name = "idmesero")
    private MeseroModel mesero;

    @ManyToOne
    @JoinColumn(name = "idusuario")
    private UsuarioModel usuario;

    public PedidoEstadoModel() {
    }

    public Integer getIdpedidoestado() {
        return idpedidoestado;
    }

    public void setIdpedidoestado(Integer idpedidoestado) {
        this.idpedidoestado = idpedidoestado;
    }

    public LocalDateTime getFecha() {
        return fecha;
    }

    public void setFecha(LocalDateTime fecha) {
        this.fecha = fecha;
    }

    public EstadoPedidoModel getEstado() {
        return estado;
    }

    public void setEstado(EstadoPedidoModel estado) {
        this.estado = estado;
    }

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    public PedidoModel getPedido() {
        return pedido;
    }

    public void setPedido(PedidoModel pedido) {
        this.pedido = pedido;
    }

    @JsonProperty("idpedido")
    public Integer getIdpedido() {
        return pedido != null ? pedido.getIdpedido() : null;
    }

    public MeseroModel getMesero() {
        return mesero;
    }

    public void setMesero(MeseroModel mesero) {
        this.mesero = mesero;
    }

    public UsuarioModel getUsuario() {
        return usuario;
    }

    public void setUsuario(UsuarioModel usuario) {
        this.usuario = usuario;
    }

}
