package pe.edu.restaurante.backend_restaurante.dto;

import java.math.BigDecimal;

public record LineaPedidoQr(Integer idpedido, String nombre, Integer cantidad, BigDecimal precioUnitario) {}
