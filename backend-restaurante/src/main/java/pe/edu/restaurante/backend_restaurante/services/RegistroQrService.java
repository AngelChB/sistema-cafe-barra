package pe.edu.restaurante.backend_restaurante.services;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.Map;
import java.util.HexFormat;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;
import pe.edu.restaurante.backend_restaurante.dto.SolicitudPedidoQr;
import tools.jackson.databind.json.JsonMapper;

@Service
public class RegistroQrService {
    private static final String ENVIOS = "restaurante.enviosQr";
    private final PedidoService pedidos;
    private final SeguimientoQrService seguimiento;
    private final JsonMapper json = JsonMapper.builder().build();

    public RegistroQrService(PedidoService pedidos, SeguimientoQrService seguimiento) {
        this.pedidos = pedidos;
        this.seguimiento = seguimiento;
    }

    public Resultado registrar(Integer mesa, SolicitudPedidoQr datos, String clave, HttpSession sesion) {
        if (clave == null || !clave.matches("[a-f0-9]{32}")) {
            throw new IllegalArgumentException("Actualiza la carta y vuelve a intentar el envío.");
        }
        String huella = huella(mesa, datos);
        synchronized (sesion) {
            Map<String, Envio> envios = new HashMap<>();
            if (sesion.getAttribute(ENVIOS) instanceof Map<?, ?> anteriores) {
                anteriores.forEach((id, envio) -> {
                    if (id instanceof String texto && envio instanceof Envio valor) envios.put(texto, valor);
                });
            }
            Envio anterior = envios.get(clave);
            if (anterior != null) {
                if (!anterior.huella().equals(huella)) {
                    throw new IllegalStateException("Este envío ya se usó con otros datos. Revisa Mis pedidos antes de continuar.");
                }
                return new Resultado(anterior.idpedido(), true);
            }
            Integer idpedido = pedidos.registrarSolicitudQr(mesa, datos).getIdpedido();
            seguimiento.registrarAcceso(sesion, idpedido);
            envios.put(clave, new Envio(huella, idpedido));
            sesion.setAttribute(ENVIOS, Map.copyOf(envios));
            return new Resultado(idpedido, false);
        }
    }

    private String huella(Integer mesa, SolicitudPedidoQr datos) {
        try {
            byte[] contenido = (mesa + ":" + json.writeValueAsString(datos)).getBytes(StandardCharsets.UTF_8);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(contenido));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("No se pudo procesar el envío.");
        }
    }

    public record Resultado(Integer idpedido, boolean repetido) {}
    private record Envio(String huella, Integer idpedido) {}
}
