package pe.edu.restaurante.backend_restaurante.services;

import static org.junit.jupiter.api.Assertions.*;
import java.io.IOException;
import java.net.http.HttpRequest;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Flow;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class CorreoRecuperacionTest {
    static class Envio extends CorreoRecuperacion {
        HttpRequest solicitud;
        int estado = 201;
        Envio(String origen) { super("clave-ficticia", "correo@example.com", origen); }
        @Override protected int enviarSolicitud(HttpRequest solicitud) {
            this.solicitud = solicitud;
            return estado;
        }
    }

    @Test void exigeCredencialesYOrigenConfiable() {
        assertThrows(ResponseStatusException.class, () -> new CorreoRecuperacion("", "correo@example.com", "http://localhost:4200").comprobarConfiguracion());
        for (String origen : new String[]{"http://example.com", "https://example.com/otra", "https://example.com?x=1", "https://u:p@example.com", "http://10.999.1.1:4200"})
            assertThrows(ResponseStatusException.class, () -> new Envio(origen).comprobarConfiguracion(), origen);
        for (String origen : new String[]{"http://localhost:4200", "http://10.214.44.129:4200", "http://192.168.1.15:4200", "http://172.16.1.1:4200", "https://restaurante.example.com"})
            assertDoesNotThrow(() -> new Envio(origen).comprobarConfiguracion(), origen);
    }

    @Test void construyeEnlaceMovilYUsaApiBrevoSinEnviarCorreosReales() throws Exception {
        var envio = new Envio("http://10.214.44.129:4200/");
        envio.enviar("destino@example.com", "A".repeat(43), true);
        assertEquals("https://api.brevo.com/v3/smtp/email", envio.solicitud.uri().toString());
        assertEquals("clave-ficticia", envio.solicitud.headers().firstValue("api-key").orElseThrow());
        var contenido = new StringBuilder();
        envio.solicitud.bodyPublisher().orElseThrow().subscribe(new Flow.Subscriber<ByteBuffer>() {
            public void onSubscribe(Flow.Subscription subscription) { subscription.request(Long.MAX_VALUE); }
            public void onNext(ByteBuffer buffer) { contenido.append(StandardCharsets.UTF_8.decode(buffer)); }
            public void onError(Throwable error) { fail(error); }
            public void onComplete() {}
        });
        assertTrue(contenido.toString().contains("http://10.214.44.129:4200/recuperar#verificar=" + "A".repeat(43)));
        assertTrue(contenido.toString().contains("destino@example.com"));
    }

    @Test void rechazoDelProveedorNoEsExito() {
        var envio = new Envio("http://localhost:4200");
        envio.estado = 401;
        assertThrows(IOException.class, () -> envio.enviar("destino@example.com", "A".repeat(43), false));
    }
}
