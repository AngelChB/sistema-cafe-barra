package pe.edu.restaurante.backend_restaurante.services;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RedLocalService {
    public static List<String> origenesFrontend() {
        var origenes=new ArrayList<>(List.of("http://localhost:4200","http://127.0.0.1:4200"));
        try { origenes.add("http://"+new RedLocalService().detectar()+":4200"); }
        catch(ResponseStatusException sinRed) { /* El acceso local sigue disponible sin conexión. */ }
        return List.copyOf(origenes);
    }

    record Direccion(String adaptador, InetAddress ip, boolean activa, boolean virtual, boolean loopback) {}

    public String detectar() {
        try {
            var direcciones = new ArrayList<Direccion>();
            var interfaces = NetworkInterface.getNetworkInterfaces();
            if (interfaces != null) {
                for (var red : Collections.list(interfaces)) {
                    String nombre = red.getName() + " " + red.getDisplayName();
                    for (var ip : Collections.list(red.getInetAddresses())) {
                        direcciones.add(new Direccion(nombre, ip, red.isUp(), red.isVirtual(), red.isLoopback()));
                    }
                }
            }
            return seleccionar(direcciones);
        } catch (SocketException e) {
            throw sinConexion();
        }
    }

    static String seleccionar(List<Direccion> direcciones) {
        return direcciones.stream()
                .filter(d -> d.activa() && !d.virtual() && !d.loopback())
                .filter(d -> d.ip() instanceof Inet4Address && d.ip().isSiteLocalAddress()
                        && !d.ip().isLoopbackAddress() && !d.ip().isLinkLocalAddress())
                .filter(d -> !d.adaptador().toLowerCase(Locale.ROOT).matches(
                        ".*(virtualbox|vmware|hyper-v|vethernet|wsl|docker|loopback|wi-fi direct|vpn|tunnel|tailscale|zerotier|wireguard|openvpn|tap-windows|tun[0-9]).*"))
                .sorted(Comparator.comparingInt(RedLocalService::prioridad)
                        .thenComparing(d -> d.ip().getHostAddress()))
                .map(d -> d.ip().getHostAddress())
                .findFirst().orElseThrow(RedLocalService::sinConexion);
    }

    private static int prioridad(Direccion direccion) {
        String nombre = direccion.adaptador().toLowerCase(Locale.ROOT);
        return nombre.matches(".*(wi-fi|wifi|wireless|wlan|802\\.11).*" ) ? 0 : 1;
    }

    private static ResponseStatusException sinConexion() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "No se detectó una conexión de red para los QR. Conecta la laptop al Wi-Fi o a los datos compartidos y vuelve a descargar.");
    }
}
