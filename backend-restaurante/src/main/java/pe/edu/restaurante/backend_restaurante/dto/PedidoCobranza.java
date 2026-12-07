package pe.edu.restaurante.backend_restaurante.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record PedidoCobranza(Integer idpedido, LocalDateTime fecha, String cliente, Integer mesa,
        String origenPedido, BigDecimal total, Integer cuenta, List<Integer> pedidos) {

    public PedidoCobranza(Integer idpedido, LocalDateTime fecha, String cliente, Integer mesa,
            String origenPedido, BigDecimal total) {
        this(idpedido,fecha,cliente,mesa,origenPedido,total,null,List.of(idpedido));
    }

    public PedidoCobranza {
        if (total == null) {
            total = BigDecimal.ZERO;
        }
    }

    public record Detalle(PedidoCobranza pedido, List<Linea> lineas) {
    }

    public record Linea(Integer iddetalle, String producto, Integer cantidad, BigDecimal precioUnitario,
            BigDecimal subtotal, String observacion, String urlimg) {
    }
}
