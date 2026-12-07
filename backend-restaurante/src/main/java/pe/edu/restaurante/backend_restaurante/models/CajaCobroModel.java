package pe.edu.restaurante.backend_restaurante.models;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name="caja_cobro")
@org.hibernate.annotations.Check(name="chk_caja_cobro_importes",constraints="monto > 0 and efectivo >= 0 and electronico >= 0 and monto = efectivo + electronico")
public class CajaCobroModel {
    @Id @Column(name="idpago")
    private Integer idpago;

    @MapsId @OneToOne(fetch=FetchType.LAZY) @JoinColumn(name="idpago",nullable=false)
    private PagoModel pago;

    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="turno",nullable=false)
    private CajaTurnoModel turno;

    @Column(name="fecha")
    private LocalDateTime fecha;

    @Column(name="metodo",length=30)
    private String metodo;

    @Column(name="monto",precision=10,scale=2,nullable=false)
    private BigDecimal monto;

    @Column(name="efectivo",precision=10,scale=2,nullable=false)
    private BigDecimal efectivo;

    @Column(name="electronico",precision=10,scale=2,nullable=false)
    private BigDecimal electronico;

    @Column(name="prueba")
    private Boolean prueba;

    public CajaCobroModel() {}

    public Integer getIdpago() { return idpago; }
    public void setIdpago(Integer idpago) { this.idpago = idpago; }
    public PagoModel getPago() { return pago; }
    public void setPago(PagoModel pago) { this.pago = pago; }
    public CajaTurnoModel getTurno() { return turno; }
    public void setTurno(CajaTurnoModel turno) { this.turno = turno; }
    public LocalDateTime getFecha() { return fecha; }
    public void setFecha(LocalDateTime fecha) { this.fecha = fecha; }
    public String getMetodo() { return metodo; }
    public void setMetodo(String metodo) { this.metodo = metodo; }
    public BigDecimal getMonto() { return monto; }
    public void setMonto(BigDecimal monto) { this.monto = monto; }
    public BigDecimal getEfectivo() { return efectivo; }
    public void setEfectivo(BigDecimal efectivo) { this.efectivo = efectivo; }
    public BigDecimal getElectronico() { return electronico; }
    public void setElectronico(BigDecimal electronico) { this.electronico = electronico; }
    public Boolean getPrueba() { return prueba; }
    public void setPrueba(Boolean prueba) { this.prueba = prueba; }
}
