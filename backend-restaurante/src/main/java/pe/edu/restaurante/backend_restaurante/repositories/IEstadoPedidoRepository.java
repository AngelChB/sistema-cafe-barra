package pe.edu.restaurante.backend_restaurante.repositories;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import pe.edu.restaurante.backend_restaurante.models.EstadoPedidoModel;

@Repository
public interface IEstadoPedidoRepository extends JpaRepository<EstadoPedidoModel, Integer> {

    boolean existsByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdestadoNot(String nombre, Integer idestado);

    Optional<EstadoPedidoModel> findByNombreIgnoreCase(String nombre);

}
