package pe.edu.restaurante.backend_restaurante.models;

import jakarta.persistence.*;

@Entity
@Table(name="caja_intento")
public class CajaIntentoModel {
    @Id @Column(name="intento",length=32,columnDefinition="CHAR(32)")
    private String intento;

    @MapsId @OneToOne(fetch=FetchType.LAZY,optional=false)
    @JoinColumn(name="intento",nullable=false,foreignKey=@ForeignKey(name="fk_caja_intento_izipay"))
    private IzipayIntentoModel intentoIzipay;

    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="turno",nullable=false)
    private CajaTurnoModel turno;

    public CajaIntentoModel() {}

    public String getIntento() { return intento; }
    public void setIntento(String intento) { this.intento = intento; }
    public IzipayIntentoModel getIntentoIzipay() { return intentoIzipay; }
    public void setIntentoIzipay(IzipayIntentoModel intentoIzipay) { this.intentoIzipay = intentoIzipay; }
    public CajaTurnoModel getTurno() { return turno; }
    public void setTurno(CajaTurnoModel turno) { this.turno = turno; }
}
