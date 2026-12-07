package pe.edu.restaurante.backend_restaurante.repositories;

import java.util.*;
import java.time.LocalDateTime;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import pe.edu.restaurante.backend_restaurante.models.*;

public interface IIzipayIntentoJpaRepository extends JpaRepository<IzipayIntentoModel, String> {
    Optional<IzipayIntentoModel> findByActivo(Integer pedido);
    Optional<IzipayIntentoModel> findTopByPedido_IdpedidoOrderByCreadoDescIdDesc(Integer pedido);
    Optional<IzipayIntentoModel> findByTransaccion(String transaccion);
    Optional<IzipayIntentoModel> findByPago_Idpago(Integer pago);
    List<IzipayIntentoModel> findByPago_IdpagoIn(Collection<Integer> pagos);
    @Query("select i from IzipayIntentoModel i left join CajaIntentoModel c on c.intento=i.id where i.activo is not null and (c.turno.id=:turno or c.intento is null) order by i.creado")
    List<IzipayIntentoModel> pendientes(long turno);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from IzipayIntentoModel i where i.id=:id")
    Optional<IzipayIntentoModel> bloquear(String id);
}
