package pe.edu.restaurante.backend_restaurante.services;

import java.util.ArrayList;
import java.util.NoSuchElementException;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import pe.edu.restaurante.backend_restaurante.repositories.IClienteRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IPedidoRepository;
import pe.edu.restaurante.backend_restaurante.models.ClienteModel;

@Service
public class ClienteService {

    @Autowired
    private IClienteRepository clienteRepository;

    @Autowired
    private IPedidoRepository pedidoRepository;

    public ArrayList<ClienteModel> listarClientes() {
        return new ArrayList<>(clienteRepository.findAll());
    }

    public Optional<ClienteModel> listarClientePorId(Integer idcliente) {
        return clienteRepository.findById(idcliente);
    }

    public Optional<ClienteModel> buscarClientePorDni(String dni) {
        if (dni == null || !dni.trim().matches("\\d{8}")) {
            throw new IllegalArgumentException("El DNI debe tener exactamente 8 dígitos.");
        }

        return clienteRepository.findByDni(dni.trim());
    }

    public ClienteModel nuevoCliente(ClienteModel datos) {
        validarDatos(datos);

        if (datos.getDni() != null && clienteRepository.existsByDni(datos.getDni())) {
            throw new IllegalStateException("Ya existe un cliente con el DNI indicado.");
        }

        ClienteModel cliente = new ClienteModel();
        cliente.setNombre(datos.getNombre().trim());
        cliente.setTelefono(datos.getTelefono());
        cliente.setDni(datos.getDni());

        return clienteRepository.save(cliente);
    }

    public ClienteModel actualizarCliente(Integer idcliente, ClienteModel datos) {
        ClienteModel cliente = clienteRepository.findById(idcliente)
                .orElseThrow(() -> new NoSuchElementException("Cliente no encontrado."));

        validarDatos(datos);

        if (datos.getDni() != null
                && clienteRepository.existsByDniAndIdclienteNot(datos.getDni(), idcliente)) {
            throw new IllegalStateException("Ya existe otro cliente con el DNI indicado.");
        }

        cliente.setNombre(datos.getNombre().trim());
        cliente.setTelefono(datos.getTelefono());
        cliente.setDni(datos.getDni());

        return clienteRepository.save(cliente);
    }

    public void eliminarCliente(Integer idcliente) {
        if (!clienteRepository.existsById(idcliente)) {
            throw new NoSuchElementException("Cliente no encontrado.");
        }

        if (pedidoRepository.existsByCliente_Idcliente(idcliente)) {
            throw new IllegalStateException("No se puede eliminar el cliente porque tiene pedidos registrados.");
        }

        clienteRepository.deleteById(idcliente);
    }

    private void validarDatos(ClienteModel datos) {
        if (datos.getNombre() == null || datos.getNombre().isBlank()) {
            throw new IllegalArgumentException("El nombre del cliente es obligatorio.");
        }

        if (datos.getDni() != null) {
            String dni = datos.getDni().trim();

            if (dni.isEmpty()) {
                datos.setDni(null);
            } else if (!dni.matches("\\d{8}")) {
                throw new IllegalArgumentException("El DNI debe tener exactamente 8 dígitos.");
            } else {
                datos.setDni(dni);
            }
        }
    }

}
