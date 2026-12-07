package pe.edu.restaurante.backend_restaurante.dto;

import java.math.BigDecimal;

public record RegistroPagoCobranza(Metodo metodo, BigDecimal totalEsperado, BigDecimal montoRecibido) {
    public enum Metodo {
        EFECTIVO, TARJETA, YAPE_PLIN, IZIPAY, MIXTO
    }

    public record Confirmacion(Integer idpago, Integer idpedido, Metodo metodo, BigDecimal monto,
            BigDecimal vuelto, BigDecimal efectivo, BigDecimal izipay) {
        public Confirmacion(Integer idpago,Integer idpedido,Metodo metodo,BigDecimal monto,BigDecimal vuelto) {
            this(idpago,idpedido,metodo,monto,vuelto,metodo==Metodo.EFECTIVO?monto:BigDecimal.ZERO,
                    metodo==Metodo.IZIPAY?monto:BigDecimal.ZERO);
        }
    }
}
