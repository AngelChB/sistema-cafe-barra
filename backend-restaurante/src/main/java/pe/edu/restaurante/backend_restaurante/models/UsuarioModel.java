package pe.edu.restaurante.backend_restaurante.models;

import java.util.LinkedHashSet;
import java.util.Set;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonGetter;
import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;

@Entity
@Table(name = "usuario")
public class UsuarioModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer idusuario;

    @ManyToMany
    @JoinTable(name = "usuariorol",
            joinColumns = @JoinColumn(name = "idusuario"),
            inverseJoinColumns = @JoinColumn(name = "idrol"))
    private Set<RolModel> roles = new LinkedHashSet<>();

    @Column(name = "nombre", nullable = false, length = 45)
    private String nombre;

    @Column(name = "login", nullable = false, unique = true, length = 45)
    private String login;

    @Column(name = "clave", nullable = false, length = 255)
    private String clave;

    public Integer getIdusuario() {
        return idusuario;
    }

    public void setIdusuario(Integer idusuario) {
        this.idusuario = idusuario;
    }

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    public Set<RolModel> getRoles() {
        return roles;
    }

    public void setRoles(Set<RolModel> roles) {
        if (this.roles != roles) {
            this.roles.clear();
            this.roles.addAll(roles);
        }
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getLogin() {
        return login;
    }

    @JsonGetter("usuario")
    public String getUsuario() {
        return login;
    }

    @JsonAlias("usuario")
    public void setLogin(String login) {
        this.login = login;
    }

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    public String getClave() {
        return clave;
    }

    public void setClave(String clave) {
        this.clave = clave;
    }
}
