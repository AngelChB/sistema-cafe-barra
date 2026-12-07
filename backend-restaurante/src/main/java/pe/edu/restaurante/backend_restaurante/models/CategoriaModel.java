package pe.edu.restaurante.backend_restaurante.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity 
@Table (name="categoria")
@org.hibernate.annotations.Check(name="chk_categoria_nombre",constraints="length(trim(nombre)) > 0")
public class CategoriaModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer idcategoria;

    @Column(name = "nombre", unique = true, nullable = false)
    private String nombre;

    public CategoriaModel() {
    }

    public Integer getIdcategoria() {
        return idcategoria;
    }
   
    public void setIdcategoria(Integer idcategoria) {
        this.idcategoria = idcategoria;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

}
