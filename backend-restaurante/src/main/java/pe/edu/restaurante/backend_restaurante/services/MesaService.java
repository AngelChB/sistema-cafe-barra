package pe.edu.restaurante.backend_restaurante.services;

import java.util.ArrayList;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import pe.edu.restaurante.backend_restaurante.repositories.IMesaRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IPedidoRepository;
import pe.edu.restaurante.backend_restaurante.models.MesaModel;

@Service
public class MesaService {

    @Autowired
    private IMesaRepository mesaRepository;

    @Autowired
    private IPedidoRepository pedidoRepository;

    public ArrayList<MesaModel> listarMesas() {
        var ocupadas = new HashSet<>(pedidoRepository.listarMesasConPedidosAbiertos());
        var resultado = new ArrayList<MesaModel>();
        for (var mesa : mesaRepository.findAll()) {
            resultado.add(conEstado(mesa, ocupadas.contains(mesa.getIdmesa())));
        }
        return resultado;
    }

    public Optional<MesaModel> listarMesaPorId(Integer idmesa) {
        return mesaRepository.findById(idmesa)
                .map(mesa -> conEstado(mesa, pedidoRepository.contarPedidosAbiertosEnMesa(idmesa) > 0));
    }

    public MesaModel nuevaMesa(MesaModel datos) {
        validarDatos(datos);

        if (mesaRepository.existsByNumero(datos.getNumero())) {
            throw new IllegalStateException("Ya existe una mesa con el número indicado.");
        }

        MesaModel mesa = new MesaModel();
        mesa.setNumero(datos.getNumero());
        mesa.setEstado("LIBRE");

        return mesaRepository.save(mesa);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MesaModel actualizarMesa(Integer idmesa, MesaModel datos) {
        MesaModel mesa = mesaRepository.findByIdForUpdate(idmesa)
                .orElseThrow(() -> new NoSuchElementException("Mesa no encontrada."));

        validarDatos(datos);

        if (mesaRepository.existsByNumeroAndIdmesaNot(datos.getNumero(), idmesa)) {
            throw new IllegalStateException("Ya existe otra mesa con el número indicado.");
        }

        mesa.setNumero(datos.getNumero());
        mesaRepository.save(mesa);
        actualizarOcupacion(mesa);
        return mesa;
    }

    public void eliminarMesa(Integer idmesa) {
        if (!mesaRepository.existsById(idmesa)) {
            throw new NoSuchElementException("Mesa no encontrada.");
        }

        if (pedidoRepository.existsByMesa_Idmesa(idmesa)) {
            throw new IllegalStateException("No se puede eliminar la mesa porque tiene pedidos registrados.");
        }

        mesaRepository.deleteById(idmesa);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void bloquearMesas(MesaModel... mesas) {
        for (Integer idmesa : idsOrdenados(mesas)) {
            mesaRepository.findByIdForUpdate(idmesa)
                    .orElseThrow(() -> new NoSuchElementException("Mesa no encontrada."));
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void actualizarOcupacion(MesaModel... mesas) {
        List<Integer> ids = idsOrdenados(mesas);
        if (ids.isEmpty()) return;
        bloquearMesas(mesas);
        pedidoRepository.flush();
        for (Integer idmesa : ids) {
            String estado = pedidoRepository.contarPedidosAbiertosEnMesa(idmesa) > 0 ? "OCUPADA" : "LIBRE";
            mesaRepository.actualizarEstadoOcupacion(idmesa, estado);
            for (MesaModel mesa : mesas) {
                if (mesa != null && idmesa.equals(mesa.getIdmesa())) mesa.setEstado(estado);
            }
        }
    }

    private List<Integer> idsOrdenados(MesaModel... mesas) {
        return Arrays.stream(mesas).filter(Objects::nonNull).map(MesaModel::getIdmesa)
                .filter(Objects::nonNull).distinct().sorted().toList();
    }

    private MesaModel conEstado(MesaModel original, boolean ocupada) {
        MesaModel mesa = new MesaModel();
        mesa.setIdmesa(original.getIdmesa());
        mesa.setNumero(original.getNumero());
        mesa.setEstado(ocupada ? "OCUPADA" : "LIBRE");
        return mesa;
    }

    private void validarDatos(MesaModel datos) {
        if (datos.getNumero() == null || datos.getNumero() <= 0) {
            throw new IllegalArgumentException("El número de mesa debe ser mayor que cero.");
        }
    }

}
