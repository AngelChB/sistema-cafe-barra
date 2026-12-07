package pe.edu.restaurante.backend_restaurante.models;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name="usuario_recuperacion")
public class UsuarioRecuperacionModel {
    @Id @Column(name="idusuario")
    private Integer idusuario;

    @MapsId @OneToOne(fetch=FetchType.LAZY) @JoinColumn(name="idusuario",nullable=false)
    private UsuarioModel usuario;

    @Column(name="correo",length=254,unique=true)
    private String correo;

    @Column(name="verificado")
    private Boolean verificado;

    @Column(name="token_hash",length=64,columnDefinition="CHAR(64)",unique=true)
    private String tokenHash;

    @Column(name="vence")
    private LocalDateTime vence;

    @Column(name="ultimo_envio")
    private LocalDateTime ultimoEnvio;

    public UsuarioRecuperacionModel() {}

    public Integer getIdusuario() { return idusuario; }
    public void setIdusuario(Integer idusuario) { this.idusuario = idusuario; }
    public UsuarioModel getUsuario() { return usuario; }
    public void setUsuario(UsuarioModel usuario) { this.usuario = usuario; }
    public String getCorreo() { return correo; }
    public void setCorreo(String correo) { this.correo = correo; }
    public Boolean getVerificado() { return verificado; }
    public void setVerificado(Boolean verificado) { this.verificado = verificado; }
    public String getTokenHash() { return tokenHash; }
    public void setTokenHash(String tokenHash) { this.tokenHash = tokenHash; }
    public LocalDateTime getVence() { return vence; }
    public void setVence(LocalDateTime vence) { this.vence = vence; }
    public LocalDateTime getUltimoEnvio() { return ultimoEnvio; }
    public void setUltimoEnvio(LocalDateTime ultimoEnvio) { this.ultimoEnvio = ultimoEnvio; }
}
