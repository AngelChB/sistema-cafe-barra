package pe.edu.restaurante.backend_restaurante.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record PedidoClienteQr(Integer idpedido, Integer mesa, LocalDateTime fecha, String estado,
        List<LineaPedidoQr> productos, BigDecimal total) {}
