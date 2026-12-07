package pe.edu.restaurante.backend_restaurante.services;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import pe.edu.restaurante.backend_restaurante.dto.ResultadoDni;
import pe.edu.restaurante.backend_restaurante.repositories.IClienteRepository;
import tools.jackson.databind.json.JsonMapper;

@Service
public class DniService {
    private final IClienteRepository clientes;
    private final String token;
    private final URI endpoint;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final JsonMapper json = JsonMapper.builder().build();
    private final Map<String, ConsultaGuardada> recientes = new LinkedHashMap<>();

    @Autowired
    public DniService(IClienteRepository clientes, @Value("${restaurante.dni.token:}") String token) {
        this(clientes, token, URI.create("https://api.apiperu.pe/dni"));
    }

    DniService(IClienteRepository clientes, String token, URI endpoint) {
        this.clientes = clientes;
        this.token = token.trim();
        this.endpoint = endpoint;
    }

    public ResultadoDni consultar(String dni, HttpSession sesion) {
        if (dni == null || !dni.matches("[0-9]{8}")) {
            throw new IllegalArgumentException("El DNI debe tener exactamente 8 dígitos.");
        }
        if (!permitirConsulta(sesion)) {
            return sinNombre(dni, "Espera un minuto para volver a consultar, o escribe el nombre manualmente.");
        }
        var registrado = clientes.findByDni(dni);
        if (registrado.isPresent()) {
            var cliente = registrado.get();
            return new ResultadoDni(dni, cliente.getNombre(), cliente.getIdcliente(), cliente.getTelefono(),
                    "Cliente encontrado en Gestión Restaurante.");
        }
        return consultarProveedor(dni);
    }

    private boolean permitirConsulta(HttpSession sesion) {
        synchronized (sesion) {
            long ahora = System.currentTimeMillis();
            long[] contador = (long[]) sesion.getAttribute("restaurante.consultasDni");
            if (contador == null || ahora - contador[0] >= 60_000) {
                contador = new long[] { ahora, 0 };
            }
            if (contador[1] >= 6) return false;
            contador[1]++;
            sesion.setAttribute("restaurante.consultasDni", contador);
            return true;
        }
    }

    private synchronized ResultadoDni consultarProveedor(String dni) {
        long ahora = System.currentTimeMillis();
        recientes.entrySet().removeIf(entrada -> entrada.getValue().vence() <= ahora);
        var anterior = recientes.get(dni);
        if (anterior != null) return anterior.resultado();
        if (token.isBlank()) {
            return sinNombre(dni, "La consulta externa aún no está configurada. Escribe el nombre manualmente.");
        }
        try {
            var peticion = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(8))
                    .header("Authorization", "Bearer " + token)
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(Map.of("dni", dni))))
                    .build();
            var respuesta = http.send(peticion, HttpResponse.BodyHandlers.ofString());
            if (respuesta.statusCode() != 200) {
                return sinNombre(dni, "No se pudo consultar el DNI. Escribe el nombre manualmente.");
            }
            var cuerpo = json.readTree(respuesta.body());
            var datos = cuerpo.path("data");
            if (!cuerpo.path("success").asBoolean(false) || !dni.equals(datos.path("numero").asString(""))) {
                return sinNombre(dni, "No se encontró el DNI. Escribe el nombre manualmente.");
            }
            String nombre = String.join(" ", datos.path("nombres").asString(""),
                    datos.path("apellido_paterno").asString(""), datos.path("apellido_materno").asString(""))
                    .trim().replaceAll("\\s+", " ");
            if (nombre.isBlank()) nombre = datos.path("nombre_completo").asString("").trim();
            if (nombre.isBlank()) return sinNombre(dni, "No se encontró el nombre. Puedes escribirlo manualmente.");
            String mensaje = nombre.length() > 45
                    ? "El nombre supera 45 caracteres. Abrevíalo antes de continuar."
                    : "Nombre encontrado. Confirma que tus datos sean correctos.";
            var resultado = new ResultadoDni(dni, nombre, null, null, mensaje);
            if (recientes.size() >= 500) recientes.remove(recientes.keySet().iterator().next());
            recientes.put(dni, new ConsultaGuardada(resultado, ahora + 900_000));
            return resultado;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (IOException | RuntimeException ex) {
        }
        return sinNombre(dni, "La consulta no está disponible. Escribe el nombre manualmente.");
    }

    private ResultadoDni sinNombre(String dni, String mensaje) {
        return new ResultadoDni(dni, null, null, null, mensaje);
    }

    private record ConsultaGuardada(ResultadoDni resultado, long vence) {}
}
