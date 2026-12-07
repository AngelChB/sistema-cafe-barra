package pe.edu.restaurante.backend_restaurante.dto;

import java.util.List;

public record SolicitudPedidoQr(String nombre, String dni, String notas, List<Linea> productos, Integer cuenta) {
    public SolicitudPedidoQr(String nombre, String dni, String notas, List<Linea> productos) {
        this(nombre,dni,notas,productos,null);
    }
    public record Linea(Integer idproducto, Integer cantidad) {}
}
