package pe.edu.restaurante.backend_restaurante.dto;

import java.time.LocalDateTime;

public record PedidoQrCabecera(Integer idpedido, Integer mesa, LocalDateTime fecha, String estado) {}
