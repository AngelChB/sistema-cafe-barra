package pe.edu.restaurante.backend_restaurante.services;

import static org.junit.jupiter.api.Assertions.*;
import java.net.InetAddress;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import pe.edu.restaurante.backend_restaurante.services.RedLocalService.Direccion;

class RedLocalServiceTest {
    private Direccion red(String nombre, String ip, boolean activa, boolean virtual) throws Exception {
        return new Direccion(nombre, InetAddress.getByName(ip), activa, virtual, false);
    }

    @Test void priorizaWifiYExcluyeVirtualBoxAunqueTengaUnaIpPrivada() throws Exception {
        var redes = List.of(red("VirtualBox Host-Only Ethernet Adapter", "192.168.56.1", true, false),
                red("Ethernet Realtek", "192.168.1.10", true, false),
                red("Wi-Fi 2 Intel Wireless", "10.214.44.129", true, false));
        assertEquals("10.214.44.129", RedLocalService.seleccionar(redes));
    }

    @Test void aceptaEthernetCuandoLaConexionWifiEstaApagada() throws Exception {
        assertEquals("192.168.1.10", RedLocalService.seleccionar(List.of(
                red("Wi-Fi", "10.214.44.129", false, false), red("Ethernet", "192.168.1.10", true, false))));
    }

    @Test void noUtilizaLoopbackVpnNiDireccionesSinRedPrivada() throws Exception {
        var error = assertThrows(ResponseStatusException.class, () -> RedLocalService.seleccionar(List.of(
                red("Loopback", "127.0.0.1", true, false), red("WireGuard VPN", "10.0.0.1", true, false),
                red("Wi-Fi", "169.254.10.1", true, false), red("Ethernet", "8.8.8.8", true, false),
                red("Wi-Fi", "192.168.1.1", true, true))));
        assertEquals(503, error.getStatusCode().value());
        assertTrue(error.getReason().contains("Conecta la laptop"));
    }

    @Test void admiteLosCambiosDeIpSinMantenerLaDireccionAnterior() throws Exception {
        assertEquals("10.10.1.2", RedLocalService.seleccionar(List.of(red("Wi-Fi", "10.10.1.2", true, false))));
        assertEquals("172.20.10.2", RedLocalService.seleccionar(List.of(red("Wi-Fi", "172.20.10.2", true, false))));
    }
}
