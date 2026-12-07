package pe.edu.restaurante.backend_restaurante.services;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;
import org.springframework.security.access.AccessDeniedException;
import pe.edu.restaurante.backend_restaurante.config.IzipayConfig;
import pe.edu.restaurante.backend_restaurante.dto.IzipayDatos.Resultado;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class IzipayFirma {
    private final IzipayConfig config;
    private final JsonMapper json = JsonMapper.builder().build();
    public IzipayFirma(IzipayConfig config) { this.config = config; }
    public JsonNode validar(Resultado respuesta) {
        config.comprobar();
        if (respuesta == null || respuesta.payloadHttp() == null || respuesta.payloadHttp().length() > 65536
                || respuesta.signature() == null || respuesta.signature().length() > 100) throw invalida();
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(config.hashKey.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] esperado = mac.doFinal(respuesta.payloadHttp().getBytes(StandardCharsets.UTF_8));
            if (!MessageDigest.isEqual(esperado, Base64.getDecoder().decode(respuesta.signature()))) throw invalida();
            JsonNode firmado = json.readTree(respuesta.payloadHttp());
            String transaccion = firmado.path("transactionId").asString("");
            if (!transaccion.matches("[A-Za-z0-9-]{5,40}")
                    || (respuesta.transactionId() != null && !transaccion.equals(respuesta.transactionId()))) throw invalida();
            return firmado;
        } catch (java.security.GeneralSecurityException | IllegalArgumentException | tools.jackson.core.JacksonException ex) {
            throw invalida();
        }
    }
    private AccessDeniedException invalida() { return new AccessDeniedException("La respuesta de pago no es verificable."); }
}
