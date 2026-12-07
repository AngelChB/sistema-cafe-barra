package pe.edu.restaurante.backend_restaurante.repositories;

import java.util.*;
import java.time.LocalDateTime;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import pe.edu.restaurante.backend_restaurante.models.*;

public interface IPedidoCancelacionRepository extends JpaRepository<PedidoCancelacionModel, Long> {
    boolean existsByActivo(Integer pedido);
    @Query("select c.activo from PedidoCancelacionModel c where c.activo is not null")
    List<Integer> pausados();
    @EntityGraph(attributePaths={"solicitadoPor","resueltoPor"})
    @Query("select c from PedidoCancelacionModel c order by case when c.estado='SOLICITADA' then 0 else 1 end,c.id desc")
    List<PedidoCancelacionModel> listar();
}
