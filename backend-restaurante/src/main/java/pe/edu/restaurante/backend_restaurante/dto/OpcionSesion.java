package pe.edu.restaurante.backend_restaurante.dto;

import java.io.Serializable;

public record OpcionSesion(Integer idopcion, String nombre, String endpoint, Integer orden)
        implements Serializable {
}
