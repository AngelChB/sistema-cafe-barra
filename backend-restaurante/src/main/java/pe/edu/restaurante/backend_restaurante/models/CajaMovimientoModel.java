package pe.edu.restaurante.backend_restaurante.models;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name="caja_movimiento")
@org.hibernate.annotations.Check(name="chk_caja_movimiento_datos",constraints="monto > 0 and tipo in ('INGRESO','RETIRO')")
public class CajaMovimientoModel {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="turno",nullable=false)
    private CajaTurnoModel turno;

    @Column(name="tipo",length=10,nullable=false)
    private String tipo;

    @Column(name="monto",precision=10,scale=2,nullable=false)
    private BigDecimal monto;

    @Column(name="motivo",length=200)
    private String motivo;

    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="usuario",nullable=false)
    private UsuarioModel usuario;

    @Column(name="fecha")
    private LocalDateTime fecha;

    public CajaMovimientoModel() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public CajaTurnoModel getTurno() { return turno; }
    public void setTurno(CajaTurnoModel turno) { this.turno = turno; }
    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }
    public BigDecimal getMonto() { return monto; }
    public void setMonto(BigDecimal monto) { this.monto = monto; }
    public String getMotivo() { return motivo; }
    public void setMotivo(String motivo) { this.motivo = motivo; }
    public UsuarioModel getUsuario() { return usuario; }
    public void setUsuario(UsuarioModel usuario) { this.usuario = usuario; }
    public LocalDateTime getFecha() { return fecha; }
    public void setFecha(LocalDateTime fecha) { this.fecha = fecha; }
}
