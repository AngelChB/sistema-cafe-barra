package pe.edu.restaurante.backend_restaurante.services;

import java.util.HashSet;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.List;
import java.math.BigDecimal;
import java.util.stream.Collectors;
import pe.edu.restaurante.backend_restaurante.dto.PedidoClienteQr;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.restaurante.backend_restaurante.dto.EstadoPedidoQr;
import pe.edu.restaurante.backend_restaurante.repositories.IPedidoRepository;

@Service
public class SeguimientoQrService {
    private static final String PEDIDOS = "restaurante.pedidosQrCliente";
    private final IPedidoRepository pedidos;

    public SeguimientoQrService(IPedidoRepository pedidos) {
        this.pedidos = pedidos;
    }

    public void registrarAcceso(HttpSession sesion, Integer idpedido) {
        synchronized (sesion) {
            Set<Integer> permitidos = new HashSet<>();
            if (sesion.getAttribute(PEDIDOS) instanceof Set<?> anteriores) {
                for (Object anterior : anteriores) {
                    if (anterior instanceof Integer id) permitidos.add(id);
                }
            }
            permitidos.add(idpedido);
            sesion.setAttribute(PEDIDOS, Set.copyOf(permitidos));
        }
    }

    @Transactional(readOnly = true)
    public List<PedidoClienteQr> listarPropios(Integer numeroMesa, HttpSession sesion) {
        Set<Integer> propios = new HashSet<>();
        if (sesion != null) {
            synchronized (sesion) {
                if (sesion.getAttribute(PEDIDOS) instanceof Set<?> anteriores) {
                    for (Object anterior : anteriores) if (anterior instanceof Integer id) propios.add(id);
                }
            }
        }
        if (propios.isEmpty()) return List.of();
        var cabeceras = pedidos.listarPropiosQr(numeroMesa, propios);
        if (cabeceras.isEmpty()) return List.of();
        var porPedido = pedidos.listarLineasPropiasQr(numeroMesa, propios).stream()
                .collect(Collectors.groupingBy(linea -> linea.idpedido()));
        return cabeceras.stream().map(cabecera -> {
            var productos = porPedido.getOrDefault(cabecera.idpedido(), List.of());
            BigDecimal total = productos.stream()
                    .map(linea -> linea.precioUnitario().multiply(BigDecimal.valueOf(linea.cantidad())))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            return new PedidoClienteQr(cabecera.idpedido(), cabecera.mesa(), cabecera.fecha(),
                    cabecera.estado(), productos, total);
        }).toList();
    }

    @Transactional(readOnly = true)
    public EstadoPedidoQr consultar(Integer numeroMesa, Integer idpedido, HttpSession sesion) {
        boolean permitido = false;
        if (sesion != null) {
            synchronized (sesion) {
                permitido = sesion.getAttribute(PEDIDOS) instanceof Set<?> propios && propios.contains(idpedido);
            }
        }
        if (!permitido) throw new NoSuchElementException("Seguimiento no disponible en este navegador.");
        return pedidos.consultarEstadoQr(numeroMesa, idpedido)
                .orElseThrow(() -> new NoSuchElementException("Seguimiento no disponible en este navegador."));
    }
}
