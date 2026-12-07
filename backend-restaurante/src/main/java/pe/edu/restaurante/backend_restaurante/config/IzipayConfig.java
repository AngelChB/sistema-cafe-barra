package pe.edu.restaurante.backend_restaurante.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Component
public class IzipayConfig {
    public final boolean habilitado;
    public final boolean sandbox;
    public final boolean demo;
    public final String comercio;
    public final String apiKey;
    public final String hashKey;
    public final String rsa;
    public final String ipn;

    public IzipayConfig(boolean habilitado, boolean sandbox, String comercio, String apiKey,
            String hashKey, String rsa, String ipn) {
        this(habilitado,sandbox,comercio,apiKey,hashKey,rsa,ipn,false);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public IzipayConfig(@Value("${RESTAURANTE_IZIPAY_ENABLED:false}") boolean habilitado,
            @Value("${RESTAURANTE_IZIPAY_SANDBOX:true}") boolean sandbox,
            @Value("${RESTAURANTE_IZIPAY_MERCHANT_CODE:}") String comercio,
            @Value("${RESTAURANTE_IZIPAY_API_KEY:}") String apiKey,
            @Value("${RESTAURANTE_IZIPAY_HASH_KEY:}") String hashKey,
            @Value("${RESTAURANTE_IZIPAY_RSA_PUBLIC_KEY:}") String rsa,
            @Value("${RESTAURANTE_IZIPAY_IPN_URL:}") String ipn,
            @Value("${RESTAURANTE_IZIPAY_DEMO:false}") boolean demo) {
        this.habilitado = habilitado; this.sandbox = sandbox; this.demo = demo;
        this.comercio = demo ? "4006089" : comercio.trim();
        this.apiKey = demo ? "VErethUtraQuxas57wuMuquprADrAHAb" : apiKey.trim();
        this.hashKey = demo ? "" : hashKey.trim();
        this.rsa = demo ? "{KEY_RSA}" : rsa.trim();
        this.ipn = demo ? "" : ipn.trim();
    }

    public boolean disponible() {
        return habilitado && (!demo || sandbox) && comercio.matches("[0-9]{1,15}") && apiKey.length() >= 16
                && (demo || !hashKey.isBlank()) && !rsa.isBlank()
                && (ipn.isBlank() ? sandbox : ipn.matches("https://[^\\s?#]+"));
    }

    public void comprobar() {
        if (!disponible()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "El pago con Izipay todavía no está disponible. Consulta con Caja.");
    }

    public String api() { return sandbox ? "https://sandbox-api-pw.izipay.pe" : "https://api-pw.izipay.pe"; }
    public String sdk() { return sandbox ? "https://sandbox-checkout.izipay.pe/payments/v1/js/index.js"
            : "https://checkout.izipay.pe/payments/v1/js/index.js"; }
}
