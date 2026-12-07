package pe.edu.restaurante.backend_restaurante.repositories;

import java.util.ArrayList;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import pe.edu.restaurante.backend_restaurante.models.ComprobanteModel;

@Repository
public interface IComprobanteRepository extends JpaRepository<ComprobanteModel, Integer> {

    boolean existsByPedido_Idpedido(Integer idpedido);

    boolean existsByTipoAndSerieAndNumero(String tipo, String serie, String numero);

    ArrayList<ComprobanteModel> findByPedido_Idpedido(Integer idpedido);

}
