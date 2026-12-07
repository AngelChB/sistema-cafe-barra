package pe.edu.restaurante.backend_restaurante.services;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.NoSuchElementException;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import pe.edu.restaurante.backend_restaurante.repositories.IComprobanteRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IPedidoRepository;
import pe.edu.restaurante.backend_restaurante.models.ComprobanteModel;
import pe.edu.restaurante.backend_restaurante.models.PedidoModel;

@Service
public class ComprobanteService {

    @Autowired
    private IComprobanteRepository comprobanteRepository;

    @Autowired
    private IPedidoRepository pedidoRepository;

    public ArrayList<ComprobanteModel> listarComprobantes() {
        return new ArrayList<>(comprobanteRepository.findAll());
    }

    public Optional<ComprobanteModel> listarComprobantePorId(Integer idcomprobante) {
        return comprobanteRepository.findById(idcomprobante);
    }

    public ArrayList<ComprobanteModel> listarComprobantesPorPedido(Integer idpedido) {
        if (!pedidoRepository.existsById(idpedido)) {
            throw new NoSuchElementException("Pedido no encontrado.");
        }

        return comprobanteRepository.findByPedido_Idpedido(idpedido);
    }

    public ComprobanteModel nuevoComprobante(ComprobanteModel datos) {
        if (datos.getPedido() == null || datos.getPedido().getIdpedido() == null) {
            throw new IllegalArgumentException("El pedido es obligatorio.");
        }

        PedidoModel pedido = pedidoRepository.findById(datos.getPedido().getIdpedido())
                .orElseThrow(() -> new IllegalArgumentException("El pedido indicado no existe."));

        if (pedido.getEstado() != null && "CANCELADO".equalsIgnoreCase(pedido.getEstado().getNombre())) {
            throw new IllegalStateException("No se puede emitir un comprobante para un pedido cancelado.");
        }

        if (datos.getTipo() == null || datos.getTipo().isBlank()
                || datos.getSerie() == null || datos.getSerie().isBlank()
                || datos.getNumero() == null || datos.getNumero().isBlank()) {
            throw new IllegalArgumentException("El tipo, la serie y el número del comprobante son obligatorios.");
        }

        String tipo = datos.getTipo().trim();
        String serie = datos.getSerie().trim();
        String numero = datos.getNumero().trim();

        if (comprobanteRepository.existsByTipoAndSerieAndNumero(tipo, serie, numero)) {
            throw new IllegalStateException("Ya existe un comprobante con el mismo tipo, serie y número.");
        }

        validarImporte(datos.getSubtotal(), "subtotal");
        validarImporte(datos.getIgv(), "IGV");
        validarImporte(datos.getTotal(), "total");

        ComprobanteModel comprobante = new ComprobanteModel();
        comprobante.setPedido(pedido);
        comprobante.setTipo(tipo);
        comprobante.setSerie(serie);
        comprobante.setNumero(numero);
        comprobante.setFecha(datos.getFecha() != null ? datos.getFecha() : LocalDateTime.now());
        comprobante.setSubtotal(datos.getSubtotal());
        comprobante.setIgv(datos.getIgv());
        comprobante.setTotal(datos.getTotal());

        return comprobanteRepository.save(comprobante);
    }

    private void validarImporte(BigDecimal importe, String nombre) {
        if (importe != null && importe.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("El " + nombre + " no puede ser negativo.");
        }
    }

}
