package pe.edu.restaurante.backend_restaurante.models;

import jakarta.persistence.*;

@Entity
@Table(name="caja_control")
@org.hibernate.annotations.Check(name="chk_caja_control_unico",constraints="id = 1")
public class CajaControlModel {
    @Id
    private Integer id;

    public CajaControlModel() {}

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
}
