package pe.edu.restaurante.backend_restaurante.repositories;

import java.util.ArrayList;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import pe.edu.restaurante.backend_restaurante.models.DetallePedidoModel;

@Repository
public interface IDetallePedidoRepository extends JpaRepository<DetallePedidoModel, Integer> {

    ArrayList<DetallePedidoModel> findByPedido_Idpedido(Integer idpedido);

}
