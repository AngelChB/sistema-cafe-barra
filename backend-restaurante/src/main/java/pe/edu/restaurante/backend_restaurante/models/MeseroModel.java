package pe.edu.restaurante.backend_restaurante.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "mesero")
public class MeseroModel {

    @Id
    @Column(name = "idmesero")
    private Integer idmesero;

    @OneToOne
    @MapsId
    @JoinColumn(name = "idmesero")
    private UsuarioModel usuario;

    public MeseroModel() {
    }

    public Integer getIdmesero() {
        if (idmesero != null) {
            return idmesero;
        }

        return usuario != null ? usuario.getIdusuario() : null;
    }

    public void setIdmesero(Integer idmesero) {
        this.idmesero = idmesero;
    }

    public UsuarioModel getUsuario() {
        return usuario;
    }

    public void setUsuario(UsuarioModel usuario) {
        this.usuario = usuario;
    }

}
