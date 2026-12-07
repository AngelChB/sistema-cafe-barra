package pe.edu.restaurante.backend_restaurante.dto;

public record ResultadoDni(String dni, String nombre, Integer idcliente, String telefono, String mensaje) {
    public NombrePublico publico() {
        return new NombrePublico(dni, nombre, mensaje);
    }

    public record NombrePublico(String dni, String nombre, String mensaje) {}
}
