package pe.edu.restaurante.backend_restaurante.services;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.restaurante.backend_restaurante.config.IzipayConfig;
import pe.edu.restaurante.backend_restaurante.repositories.IzipayIntentoRepository.Intento;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class IzipayCliente {
    private final IzipayConfig config;
    private final HttpClient http;
    private final URI base;
    private final JsonMapper json = JsonMapper.builder().build();
    @org.springframework.beans.factory.annotation.Autowired
    public IzipayCliente(IzipayConfig config) {
        this(config,HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build(),URI.create(config.api()));
    }
    IzipayCliente(IzipayConfig config,HttpClient http,URI base) { this.config=config; this.http=http; this.base=base; }

    public String token(Intento intento) {
        return token(intento,intento.transaccion());
    }

    private String token(Intento intento,String correlacion) {
        return enviar("/security/v1/Token/Generate", intento, null, Map.of("requestSource", "ECOMMERCE",
                "merchantCode", intento.comercio(), "orderNumber", intento.orden(), "publicKey", config.apiKey,
                "amount", intento.monto().toPlainString()),correlacion).path("response").path("token").asString("");
    }

    public JsonNode consultar(Intento intento) {
        String correlacion=UUID.randomUUID().toString().replace("-","");
        String token = token(intento,correlacion);
        if (token.isBlank()) throw fallo();
        return enviar("/orderinfo/v1/Transaction/Search", intento, token,
                Map.of("merchantCode", intento.comercio(), "numberOrden", intento.orden(), "language", "ESP"),correlacion);
    }

    private JsonNode enviar(String path, Intento intento, String token, Map<String, String> datos,String correlacion) {
        config.comprobar();
        if (intento.sandbox() != config.sandbox || !intento.comercio().equals(config.comercio)) throw fallo();
        try {
            var builder = HttpRequest.newBuilder(base.resolve(path)).timeout(Duration.ofSeconds(12))
                    .header("Content-Type", "application/json").header("Accept", "application/json")
                    .header("transactionId", correlacion);
            if (token != null) builder.header("Authorization", "Bearer " + token);
            var result = http.send(builder.POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(datos))).build(),
                    HttpResponse.BodyHandlers.ofString());
            if (result.body().length() > 131072) throw fallo();
            if (result.statusCode() == 400) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        token == null ? "Izipay rechazó la solicitud de sesión de pago (HTTP 400). No se abrió el checkout."
                                : "Izipay rechazó la consulta del pago (HTTP 400). El resultado todavía no está confirmado.");
            }
            boolean consultaDemo=token!=null && config.demo && config.sandbox
                    && "/orderinfo/v1/Transaction/Search".equals(path) && result.statusCode()==403;
            if (result.statusCode() != 200 && !consultaDemo) throw fallo();
            var body = json.readTree(result.body());
            if (consultaDemo) {
                if (!"MC".equals(body.path("code").asString(""))) throw fallo();
                return body;
            }
            if (!"00".equals(body.path("code").asString(""))) throw fallo();
            return body;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt(); throw fallo();
        } catch (IOException | tools.jackson.core.JacksonException ex) { throw fallo(); }
    }
    private ResponseStatusException fallo() {
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                "No se pudo confirmar la respuesta de Izipay. Verifica el estado del pago antes de reintentar.");
    }
}
