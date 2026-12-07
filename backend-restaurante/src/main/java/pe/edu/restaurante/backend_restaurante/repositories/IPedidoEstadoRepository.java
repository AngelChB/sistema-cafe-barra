package pe.edu.restaurante.backend_restaurante.repositories;

import java.util.ArrayList;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import pe.edu.restaurante.backend_restaurante.models.PedidoEstadoModel;

@Repository
public interface IPedidoEstadoRepository extends JpaRepository<PedidoEstadoModel, Integer> {

    boolean existsByPedido_Idpedido(Integer idpedido);

    boolean existsByEstado_Idestado(Integer idestado);

    boolean existsByMesero_Idmesero(Integer idmesero);

    boolean existsByUsuario_Idusuario(Integer idusuario);

    ArrayList<PedidoEstadoModel> findByPedido_IdpedidoOrderByFechaAscIdpedidoestadoAsc(Integer idpedido);

}
