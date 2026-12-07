package pe.edu.restaurante.backend_restaurante.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PagoResumenCobranza(Integer idpago, Integer idpedido, LocalDateTime fechaPago,
        String cliente, Integer mesa, String metodoPago, BigDecimal totalPagado, Integer cuenta) {
    public PagoResumenCobranza(Integer idpago,Integer idpedido,LocalDateTime fechaPago,
            String cliente,Integer mesa,String metodoPago,BigDecimal totalPagado) {
        this(idpago,idpedido,fechaPago,cliente,mesa,metodoPago,totalPagado,null);
    }
}
