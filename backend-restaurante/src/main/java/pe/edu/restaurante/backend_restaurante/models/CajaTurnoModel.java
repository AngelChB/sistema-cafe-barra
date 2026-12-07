package pe.edu.restaurante.backend_restaurante.models;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name="caja_turno")
@org.hibernate.annotations.Check(name="chk_caja_turno_importes",constraints="fondo >= 0 and (contado is null or contado >= 0) and (esperado is null or esperado >= 0) and (activo is null or activo = 1)")
public class CajaTurnoModel {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;

    @Column(name="activo",unique=true)
    private Integer activo;

    @Column(name="nombre",length=80,nullable=false)
    private String nombre;

    @Column(name="apertura")
    private LocalDateTime apertura;

    @Column(name="cierre")
    private LocalDateTime cierre;

    @Column(name="fondo",precision=10,scale=2,nullable=false)
    private BigDecimal fondo;

    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="abierto_por",nullable=false)
    private UsuarioModel abiertoPor;

    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="cerrado_por",nullable=true)
    private UsuarioModel cerradoPor;

    @Column(name="contado",precision=12,scale=2)
    private BigDecimal contado;

    @Column(name="esperado",precision=12,scale=2)
    private BigDecimal esperado;

    @Column(name="diferencia",precision=12,scale=2)
    private BigDecimal diferencia;

    @Column(name="nota",length=500)
    private String nota;

    @Column(name="resumen_json",columnDefinition="TEXT")
    private String resumenJson;

    public CajaTurnoModel() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Integer getActivo() { return activo; }
    public void setActivo(Integer activo) { this.activo = activo; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public LocalDateTime getApertura() { return apertura; }
    public void setApertura(LocalDateTime apertura) { this.apertura = apertura; }
    public LocalDateTime getCierre() { return cierre; }
    public void setCierre(LocalDateTime cierre) { this.cierre = cierre; }
    public BigDecimal getFondo() { return fondo; }
    public void setFondo(BigDecimal fondo) { this.fondo = fondo; }
    public UsuarioModel getAbiertoPor() { return abiertoPor; }
    public void setAbiertoPor(UsuarioModel abiertoPor) { this.abiertoPor = abiertoPor; }
    public UsuarioModel getCerradoPor() { return cerradoPor; }
    public void setCerradoPor(UsuarioModel cerradoPor) { this.cerradoPor = cerradoPor; }
    public BigDecimal getContado() { return contado; }
    public void setContado(BigDecimal contado) { this.contado = contado; }
    public BigDecimal getEsperado() { return esperado; }
    public void setEsperado(BigDecimal esperado) { this.esperado = esperado; }
    public BigDecimal getDiferencia() { return diferencia; }
    public void setDiferencia(BigDecimal diferencia) { this.diferencia = diferencia; }
    public String getNota() { return nota; }
    public void setNota(String nota) { this.nota = nota; }
    public String getResumenJson() { return resumenJson; }
    public void setResumenJson(String resumenJson) { this.resumenJson = resumenJson; }
}
