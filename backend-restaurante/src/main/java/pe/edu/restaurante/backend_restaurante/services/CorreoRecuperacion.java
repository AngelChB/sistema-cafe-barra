package pe.edu.restaurante.backend_restaurante.services;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.json.JsonMapper;

@Component
public class CorreoRecuperacion {
    private final HttpClient cliente = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final JsonMapper json = JsonMapper.builder().build();
    private final String apiKey;
    private final String remitente;
    private final String origen;

    public CorreoRecuperacion(@Value("${RESTAURANTE_CORREO_API_KEY:}") String apiKey,
            @Value("${RESTAURANTE_CORREO_REMITENTE:}") String remitente,
            @Value("${RESTAURANTE_CORREO_ORIGEN:}") String origen) {
        this.apiKey = apiKey.trim();
        this.remitente = remitente.trim();
        this.origen = origen.trim().replaceAll("/+$", "");
    }

    public void comprobarConfiguracion() {
        if (apiKey.isBlank() || !remitente.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+") || !origenValido()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "La recuperación por correo todavía no está disponible.");
        }
    }

    private boolean origenValido() {
        try {
            URI uri = URI.create(origen);
            String host = uri.getHost();
            if (host == null || uri.getRawUserInfo() != null || uri.getRawQuery() != null
                    || uri.getRawFragment() != null || !uri.getPath().isEmpty()
                    || uri.getPort() == 0 || uri.getPort() > 65535) return false;
            if ("https".equalsIgnoreCase(uri.getScheme())) return true;
            if (!"http".equalsIgnoreCase(uri.getScheme())) return false;
            if (host.equalsIgnoreCase("localhost") || host.equals("[::1]")) return true;
            String[] partes = host.split("\\.");
            if (partes.length != 4) return false;
            int[] ip = new int[4];
            for (int i = 0; i < 4; i++) {
                if (!partes[i].matches("[0-9]{1,3}")) return false;
                ip[i] = Integer.parseInt(partes[i]);
                if (ip[i] > 255) return false;
            }
            return ip[0] == 127 || ip[0] == 10 || ip[0] == 192 && ip[1] == 168
                    || ip[0] == 172 && ip[1] >= 16 && ip[1] <= 31;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public void enviar(String destino, String token, boolean verificar) throws IOException, InterruptedException {
        comprobarConfiguracion();
        String enlace = origen + "/recuperar#" + (verificar ? "verificar=" : "token=") + token;
        String asunto = verificar ? "Confirma tu correo de RESTAURANTE" : "Restablece tu contraseña de RESTAURANTE";
        String cuerpo = asunto + "\n\n" + enlace + "\n\nEl enlace vence en 15 minutos.";
        String contenido = json.writeValueAsString(Map.of("sender", Map.of("email", remitente, "name", "RESTAURANTE"),
                "to", List.of(Map.of("email", destino)), "subject", asunto, "textContent", cuerpo));
        var solicitud = HttpRequest.newBuilder(URI.create("https://api.brevo.com/v3/smtp/email"))
                .timeout(Duration.ofSeconds(8))
                .header("api-key", apiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(contenido)).build();
        if (enviarSolicitud(solicitud) != 201) {
            throw new IOException("El proveedor rechazó el envío.");
        }
    }

    protected int enviarSolicitud(HttpRequest solicitud) throws IOException, InterruptedException {
        return cliente.send(solicitud, HttpResponse.BodyHandlers.discarding()).statusCode();
    }
}
