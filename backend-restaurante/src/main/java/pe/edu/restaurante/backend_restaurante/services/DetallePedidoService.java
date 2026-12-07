package pe.edu.restaurante.backend_restaurante.services;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.NoSuchElementException;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import pe.edu.restaurante.backend_restaurante.repositories.IComprobanteRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IDetallePedidoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IPagoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IPedidoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IProductoRepository;
import pe.edu.restaurante.backend_restaurante.models.DetallePedidoModel;
import pe.edu.restaurante.backend_restaurante.models.PedidoModel;
import pe.edu.restaurante.backend_restaurante.models.ProductoModel;

@Service
public class DetallePedidoService {
    @Autowired private CuentaMesaService cuentas;
    private Optional<PedidoModel> buscarParaActualizar(Integer id) {
        return cuentas==null ? pedidoRepository.findByIdForUpdate(id) : Optional.of(cuentas.bloquearPedido(id));
    }

    @Autowired
    private IDetallePedidoRepository detallePedidoRepository;

    @Autowired
    private IPedidoRepository pedidoRepository;

    @Autowired
    private IProductoRepository productoRepository;

    @Autowired
    private IPagoRepository pagoRepository;

    @Autowired
    private IComprobanteRepository comprobanteRepository;

    @Autowired
    private pe.edu.restaurante.backend_restaurante.repositories.IzipayIntentoRepository intentosIzipay;

    public ArrayList<DetallePedidoModel> listarDetalles() {
        return new ArrayList<>(detallePedidoRepository.findAll());
    }

    public Optional<DetallePedidoModel> listarDetallePorId(Integer iddetalle) {
        return detallePedidoRepository.findById(iddetalle);
    }

    public ArrayList<DetallePedidoModel> listarDetallesPorPedido(Integer idpedido) {
        if (!pedidoRepository.existsById(idpedido)) {
            throw new NoSuchElementException("Pedido no encontrado.");
        }

        return detallePedidoRepository.findByPedido_Idpedido(idpedido);
    }

    @org.springframework.transaction.annotation.Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public DetallePedidoModel nuevoDetalle(DetallePedidoModel datos) {
        if (datos.getPedido() == null || datos.getPedido().getIdpedido() == null) {
            throw new IllegalArgumentException("El pedido es obligatorio.");
        }

        PedidoModel pedido = buscarParaActualizar(datos.getPedido().getIdpedido())
                .orElseThrow(() -> new IllegalArgumentException("El pedido indicado no existe."));

        validarPedidoModificable(pedido);
        ProductoModel producto = obtenerProducto(datos.getProducto());

        if (producto == null) {
            throw new IllegalArgumentException("El producto es obligatorio.");
        }

        if (datos.getCantidad() == null || datos.getCantidad() <= 0) {
            throw new IllegalArgumentException("La cantidad debe ser mayor que cero.");
        }

        BigDecimal precio = datos.getPrecioUnitario() != null
                ? datos.getPrecioUnitario()
                : producto.getPrecio();

        if (precio == null || precio.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("El precio unitario no puede ser negativo.");
        }

        DetallePedidoModel detalle = new DetallePedidoModel();
        detalle.setPedido(pedido);
        detalle.setProducto(producto);
        detalle.setCantidad(datos.getCantidad());
        detalle.setPrecioUnitario(precio);
        detalle.setObservacion(datos.getObservacion());

        return detallePedidoRepository.save(detalle);
    }

    @org.springframework.transaction.annotation.Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public DetallePedidoModel actualizarDetalle(Integer iddetalle, DetallePedidoModel datos) {
        DetallePedidoModel detalle = detallePedidoRepository.findById(iddetalle)
                .orElseThrow(() -> new NoSuchElementException("Detalle de pedido no encontrado."));

        buscarParaActualizar(detalle.getPedido().getIdpedido()).orElseThrow();
        validarPedidoModificable(detalle.getPedido());

        if (datos.getPedido() != null
                && datos.getPedido().getIdpedido() != null
                && !datos.getPedido().getIdpedido().equals(detalle.getPedido().getIdpedido())) {
            throw new IllegalArgumentException("No se puede cambiar el pedido de un detalle.");
        }

        if (datos.getProducto() != null) {
            ProductoModel producto = obtenerProducto(datos.getProducto());

            if (producto == null) {
                throw new IllegalArgumentException("El producto indicado no existe.");
            }

            detalle.setProducto(producto);
        }

        if (datos.getCantidad() != null) {
            if (datos.getCantidad() <= 0) {
                throw new IllegalArgumentException("La cantidad debe ser mayor que cero.");
            }

            detalle.setCantidad(datos.getCantidad());
        }

        if (datos.getPrecioUnitario() != null) {
            if (datos.getPrecioUnitario().compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("El precio unitario no puede ser negativo.");
            }

            detalle.setPrecioUnitario(datos.getPrecioUnitario());
        }

        detalle.setObservacion(datos.getObservacion());

        return detallePedidoRepository.save(detalle);
    }

    @org.springframework.transaction.annotation.Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public void eliminarDetalle(Integer iddetalle) {
        DetallePedidoModel detalle = detallePedidoRepository.findById(iddetalle)
                .orElseThrow(() -> new NoSuchElementException("Detalle de pedido no encontrado."));

        buscarParaActualizar(detalle.getPedido().getIdpedido()).orElseThrow();
        validarPedidoModificable(detalle.getPedido());

        detallePedidoRepository.delete(detalle);
    }

    private ProductoModel obtenerProducto(ProductoModel datos) {
        if (datos == null || datos.getIdproducto() == null) {
            return null;
        }

        return productoRepository.findById(datos.getIdproducto())
                .orElseThrow(() -> new IllegalArgumentException("El producto indicado no existe."));
    }

    private void validarPedidoModificable(PedidoModel pedido) {
        if(cuentas!=null) cuentas.exigirSinPagoEnCurso(pedido);
        if (pedido != null && intentosIzipay != null && intentosIzipay.hayPagoActivo(pedido.getIdpedido())) {
            throw new IllegalStateException("No se pueden cambiar detalles de un pedido con pago Izipay en proceso.");
        }
        if (pedido == null) {
            throw new IllegalArgumentException("El pedido del detalle no existe.");
        }

        if (pedido.getEstado() != null && "PAGADO".equalsIgnoreCase(pedido.getEstado().getNombre())) {
            throw new IllegalStateException("No se puede modificar un detalle de un pedido pagado.");
        }

        if (pagoRepository.existsByPedido_Idpedido(pedido.getIdpedido())
                || comprobanteRepository.existsByPedido_Idpedido(pedido.getIdpedido())) {
            throw new IllegalStateException(
                    "No se puede modificar el detalle porque el pedido tiene pagos o comprobantes registrados.");
        }
    }

}
