package pe.edu.restaurante.backend_restaurante.services;

import java.util.ArrayList;
import java.util.NoSuchElementException;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import pe.edu.restaurante.backend_restaurante.repositories.IEstadoPedidoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IPedidoEstadoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IPedidoRepository;
import pe.edu.restaurante.backend_restaurante.models.EstadoPedidoModel;

@Service
public class EstadoPedidoService {

    @Autowired
    private IEstadoPedidoRepository estadoPedidoRepository;

    @Autowired
    private IPedidoRepository pedidoRepository;

    @Autowired
    private IPedidoEstadoRepository pedidoEstadoRepository;

    public ArrayList<EstadoPedidoModel> listarEstados() {
        return new ArrayList<>(estadoPedidoRepository.findAll());
    }

    public Optional<EstadoPedidoModel> listarEstadoPorId(Integer idestado) {
        return estadoPedidoRepository.findById(idestado);
    }

    public EstadoPedidoModel nuevoEstado(EstadoPedidoModel datos) {
        validarDatos(datos);

        if (estadoPedidoRepository.existsByNombreIgnoreCase(datos.getNombre().trim())) {
            throw new IllegalStateException("Ya existe un estado de pedido con el nombre indicado.");
        }

        EstadoPedidoModel estado = new EstadoPedidoModel();
        estado.setNombre(datos.getNombre().trim());
        estado.setGlosa(datos.getGlosa());

        return estadoPedidoRepository.save(estado);
    }

    public EstadoPedidoModel actualizarEstado(Integer idestado, EstadoPedidoModel datos) {
        EstadoPedidoModel estado = estadoPedidoRepository.findById(idestado)
                .orElseThrow(() -> new NoSuchElementException("Estado de pedido no encontrado."));

        validarDatos(datos);

        if (estadoPedidoRepository.existsByNombreIgnoreCaseAndIdestadoNot(datos.getNombre().trim(), idestado)) {
            throw new IllegalStateException("Ya existe otro estado de pedido con el nombre indicado.");
        }

        estado.setNombre(datos.getNombre().trim());
        estado.setGlosa(datos.getGlosa());

        return estadoPedidoRepository.save(estado);
    }

    public void eliminarEstado(Integer idestado) {
        if (!estadoPedidoRepository.existsById(idestado)) {
            throw new NoSuchElementException("Estado de pedido no encontrado.");
        }

        if (pedidoRepository.existsByEstado_Idestado(idestado)
                || pedidoEstadoRepository.existsByEstado_Idestado(idestado)) {
            throw new IllegalStateException(
                    "No se puede eliminar el estado porque está asociado a pedidos o a su historial.");
        }

        estadoPedidoRepository.deleteById(idestado);
    }

    private void validarDatos(EstadoPedidoModel datos) {
        if (datos.getNombre() == null || datos.getNombre().isBlank()) {
            throw new IllegalArgumentException("El nombre del estado es obligatorio.");
        }
    }

}
