package pe.edu.restaurante.backend_restaurante.models;

import java.io.Serializable;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "rolopcion")
public class RolOpcionModel {

    @Embeddable
    public record Clave(Integer idrol, Integer idopcion) implements Serializable {
    }

    @EmbeddedId
    private Clave id;

    @Column(nullable = false)
    private Integer orden;
}
