package pe.edu.restaurante.backend_restaurante.services;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.NoSuchElementException;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.edu.restaurante.backend_restaurante.repositories.IEstadoPedidoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IMeseroRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IPedidoEstadoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IPedidoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IUsuarioRepository;
import pe.edu.restaurante.backend_restaurante.models.EstadoPedidoModel;
import pe.edu.restaurante.backend_restaurante.models.MeseroModel;
import pe.edu.restaurante.backend_restaurante.models.PedidoEstadoModel;
import pe.edu.restaurante.backend_restaurante.models.PedidoModel;
import pe.edu.restaurante.backend_restaurante.models.UsuarioModel;
import pe.edu.restaurante.backend_restaurante.security.UsuarioPrincipal;

@Service
public class PedidoEstadoService {

    @Autowired private CuentaMesaService cuentas;

    @Autowired
    private IPedidoEstadoRepository pedidoEstadoRepository;

    @Autowired
    private IPedidoRepository pedidoRepository;

    @Autowired
    private IEstadoPedidoRepository estadoPedidoRepository;

    @Autowired
    private IMeseroRepository meseroRepository;

    @Autowired
    private IUsuarioRepository usuarioRepository;

    @Autowired
    private pe.edu.restaurante.backend_restaurante.repositories.IzipayIntentoRepository intentosIzipay;

    public ArrayList<PedidoEstadoModel> listarHistorial() {
        return new ArrayList<>(pedidoEstadoRepository.findAll());
    }

    public Optional<PedidoEstadoModel> listarHistorialPorId(Integer idpedidoestado) {
        return pedidoEstadoRepository.findById(idpedidoestado);
    }

    public ArrayList<PedidoEstadoModel> listarHistorialPorPedido(Integer idpedido) {
        if (!pedidoRepository.existsById(idpedido)) {
            throw new NoSuchElementException("Pedido no encontrado.");
        }

        return pedidoEstadoRepository.findByPedido_IdpedidoOrderByFechaAscIdpedidoestadoAsc(idpedido);
    }

    @Transactional
    public PedidoEstadoModel registrarCambio(PedidoEstadoModel datos) {
        if (datos.getPedido() == null || datos.getPedido().getIdpedido() == null) {
            throw new IllegalArgumentException("El pedido es obligatorio.");
        }

        if (datos.getEstado() == null || datos.getEstado().getIdestado() == null) {
            throw new IllegalArgumentException("El estado es obligatorio.");
        }

        PedidoModel pedido = cuentas==null ? pedidoRepository.findByIdForUpdate(datos.getPedido().getIdpedido())
                .orElseThrow(() -> new IllegalArgumentException("El pedido indicado no existe."))
                : cuentas.bloquearPedido(datos.getPedido().getIdpedido());
        if(cuentas!=null) cuentas.exigirSinPagoEnCurso(pedido);

        if (intentosIzipay != null && intentosIzipay.hayPagoActivo(pedido.getIdpedido())) {
            throw new IllegalStateException("No se puede cambiar un pedido con pago Izipay en proceso.");
        }

        EstadoPedidoModel estado = estadoPedidoRepository.findById(datos.getEstado().getIdestado())
                .orElseThrow(() -> new IllegalArgumentException("El estado indicado no existe."));

        if(pedido.getCuentaMesa()!=null && (esEstado(pedido.getEstado(),"PAGADO") || esEstado(estado,"PAGADO")))
            throw new IllegalStateException("El cierre de una cuenta se registra únicamente desde Cobranza y no puede modificarse desde el historial.");

        if (esEstado(pedido.getEstado(), "CANCELADO")) {
            throw new IllegalStateException("No se puede modificar un pedido cancelado.");
        }

        if (esEstado(pedido.getEstado(), "POR_CONFIRMAR") || esEstado(estado, "POR_CONFIRMAR")) {
            throw new IllegalStateException("La solicitud QR se debe confirmar desde Pedidos.");
        }
        if (esEstado(estado, "EN_CAMINO") || esEstado(estado, "ENTREGADO")) {
            throw new IllegalStateException("Usa las acciones de envío de Cocina o confirmación de entrega del mesero.");
        }
        if (esEstado(estado, "CANCELADO")) {
            throw new IllegalStateException(
                    "Para cancelar un pedido use PUT /pedidos/{idpedido}/cancelar.");
        }

        MeseroModel mesero = null;

        if (datos.getMesero() != null && datos.getMesero().getIdmesero() != null) {
            mesero = meseroRepository.findById(datos.getMesero().getIdmesero())
                    .orElseThrow(() -> new IllegalArgumentException("El mesero indicado no existe."));
        }

        UsuarioPrincipal autor = UsuarioPrincipal.actual();
        UsuarioModel usuario = null;
        if (autor != null) {
            usuario = usuarioRepository.findById(autor.getIdusuario())
                    .orElseThrow(() -> new IllegalStateException("La cuenta de la sesión ya no existe."));
        } else if (datos.getUsuario() != null && datos.getUsuario().getIdusuario() != null) {
            usuario = usuarioRepository.findById(datos.getUsuario().getIdusuario())
                    .orElseThrow(() -> new IllegalArgumentException("El usuario indicado no existe."));
        }

        PedidoEstadoModel historial = new PedidoEstadoModel();
        historial.setFecha(datos.getFecha() != null ? datos.getFecha() : LocalDateTime.now());
        historial.setPedido(pedido);
        historial.setEstado(estado);
        historial.setMesero(mesero);
        historial.setUsuario(usuario);

        PedidoEstadoModel guardado = pedidoEstadoRepository.save(historial);

        pedido.setEstado(estado);
        pedidoRepository.save(pedido);

        return guardado;
    }

    private boolean esEstado(EstadoPedidoModel estado, String nombre) {
        return estado != null
                && estado.getNombre() != null
                && nombre.equalsIgnoreCase(estado.getNombre().trim());
    }

}
