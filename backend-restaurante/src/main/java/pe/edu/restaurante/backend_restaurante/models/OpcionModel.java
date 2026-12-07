package pe.edu.restaurante.backend_restaurante.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "opcion")
public class OpcionModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer idopcion;

    @Column(nullable = false, length = 45)
    private String nombre;

    @Column(nullable = false, length = 255)
    private String endpoint;
}
