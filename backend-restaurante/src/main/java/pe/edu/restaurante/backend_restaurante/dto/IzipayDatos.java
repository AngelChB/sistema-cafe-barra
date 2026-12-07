package pe.edu.restaurante.backend_restaurante.dto;

import java.math.BigDecimal;
import java.util.Map;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

public final class IzipayDatos {
    private IzipayDatos() {}
    public record Inicio(BigDecimal totalEsperado, BigDecimal efectivo, BigDecimal recibido, Boolean efectivoConfirmado) {
        @com.fasterxml.jackson.annotation.JsonCreator
        public Inicio {}
        public Inicio(BigDecimal totalEsperado) { this(totalEsperado,null,null,false); }
    }
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Resultado(String payloadHttp, String signature, String transactionId) {}
    public record Estado(boolean disponible, boolean sandbox, Integer idpedido, BigDecimal total,
            String estado, RegistroPagoCobranza.Confirmacion pago, boolean demo, Map<String,String> facturacion, BigDecimal efectivo, BigDecimal montoIzipay, BigDecimal vuelto) {
        public Estado(boolean disponible, boolean sandbox, Integer idpedido, BigDecimal total,
                String estado, RegistroPagoCobranza.Confirmacion pago) {
            this(disponible,sandbox,idpedido,total,estado,pago,false,Map.of(),BigDecimal.ZERO,total,BigDecimal.ZERO);
        }
    }
    public record Sesion(String intento, String authorization, String keyRSA, String sdkUrl,
            Map<String, Object> config) {}
}
