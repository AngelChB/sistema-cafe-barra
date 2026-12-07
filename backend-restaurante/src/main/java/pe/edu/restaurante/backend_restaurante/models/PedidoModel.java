package pe.edu.restaurante.backend_restaurante.models;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

@Entity
@Table(name = "pedido")
public class PedidoModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer idpedido;

    @Column(name = "cuenta_mesa")
    private Integer cuentaMesa;

    public Integer getCuentaMesa() { return cuentaMesa; }
    public void setCuentaMesa(Integer cuentaMesa) { this.cuentaMesa = cuentaMesa; }

    @ManyToOne
    @JoinColumn(name = "idcliente")
    private ClienteModel cliente;

    @ManyToOne
    @JoinColumn(name = "idmesa")
    private MesaModel mesa;

    @Column(name = "fecha", nullable = false)
    private LocalDateTime fecha;

    @ManyToOne
    @JoinColumn(name = "idestado", nullable = false)
    private EstadoPedidoModel estado;

    @ManyToOne
    @JoinColumn(name = "idcocinero")
    private CocineroModel cocinero;

    @ManyToOne
    @JoinColumn(name = "idmesero")
    private MeseroModel mesero;

    @Column(name = "origen_pedido", nullable = false)
    private String origenPedido;

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<DetallePedidoModel> detalles = new ArrayList<>();

    public PedidoModel() {
    }

    public Integer getIdpedido() {
        return idpedido;
    }

    public void setIdpedido(Integer idpedido) {
        this.idpedido = idpedido;
    }

    public ClienteModel getCliente() {
        return cliente;
    }

    public void setCliente(ClienteModel cliente) {
        this.cliente = cliente;
    }

    public MesaModel getMesa() {
        return mesa;
    }

    public void setMesa(MesaModel mesa) {
        this.mesa = mesa;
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

    public CocineroModel getCocinero() {
        return cocinero;
    }

    public void setCocinero(CocineroModel cocinero) {
        this.cocinero = cocinero;
    }

    public MeseroModel getMesero() {
        return mesero;
    }

    public void setMesero(MeseroModel mesero) {
        this.mesero = mesero;
    }

    public String getOrigenPedido() {
        return origenPedido;
    }

    public void setOrigenPedido(String origenPedido) {
        this.origenPedido = origenPedido;
    }

    public List<DetallePedidoModel> getDetalles() {
        return detalles;
    }

    public void setDetalles(List<DetallePedidoModel> detalles) {
        this.detalles = detalles;
    }

}
