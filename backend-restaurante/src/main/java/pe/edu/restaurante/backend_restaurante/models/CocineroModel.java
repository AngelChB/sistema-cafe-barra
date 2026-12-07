package pe.edu.restaurante.backend_restaurante.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "cocinero")
public class CocineroModel {

    @Id
    @Column(name = "idcocinero")
    private Integer idcocinero;

    @OneToOne
    @MapsId
    @JoinColumn(name = "idcocinero")
    private UsuarioModel usuario;

    public CocineroModel() {
    }

    public Integer getIdcocinero() {
        if (idcocinero != null) {
            return idcocinero;
        }

        return usuario != null ? usuario.getIdusuario() : null;
    }

    public void setIdcocinero(Integer idcocinero) {
        this.idcocinero = idcocinero;
    }

    public UsuarioModel getUsuario() {
        return usuario;
    }

    public void setUsuario(UsuarioModel usuario) {
        this.usuario = usuario;
    }

}
