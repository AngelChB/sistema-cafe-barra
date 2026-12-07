package pe.edu.restaurante.backend_restaurante.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class CancelacionDatos {
    private CancelacionDatos() {}
    public record Solicitud(String motivo) {}
    public record Preparado(Integer iddetalle, Integer cantidad) {}
    public record Decision(Boolean aprobar, String nota, List<Preparado> preparados) {}
    public record Linea(Integer iddetalle, String producto, int cantidad, BigDecimal precio, Integer preparados) {}
    public record Registro(long id, int idpedido, String cliente, Integer mesa, String estadoAnterior,
            String estado, String motivo, String solicitadoPor, LocalDateTime fecha,
            String resueltoPor, LocalDateTime resuelto, String nota, List<Linea> productos,
            boolean evidencia) {}
}
