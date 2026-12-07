package pe.edu.restaurante.backend_restaurante.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ComprobanteInterno(Integer idpago, LocalDateTime fechaPago, String metodoPago,
        BigDecimal totalPagado, PedidoCobranza.Detalle detalle, BigDecimal efectivo,BigDecimal izipay,BigDecimal vuelto) {
    public ComprobanteInterno(Integer idpago,LocalDateTime fechaPago,String metodoPago,BigDecimal totalPagado,PedidoCobranza.Detalle detalle) {
        this(idpago,fechaPago,metodoPago,totalPagado,detalle,BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO);
    }
}
