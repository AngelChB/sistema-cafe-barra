package pe.edu.restaurante.backend_restaurante.repositories;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import pe.edu.restaurante.backend_restaurante.dto.PagoResumenCobranza;
import pe.edu.restaurante.backend_restaurante.models.PagoModel;

@Repository
public interface IPagoRepository extends JpaRepository<PagoModel, Integer> {

    @Query("""
            select new pe.edu.restaurante.backend_restaurante.dto.PagoResumenCobranza(
                pago.idpago, pedido.idpedido, pago.fecha, cliente.nombre, mesa.numero,
                pago.metodoPago, pago.monto, pedido.cuentaMesa)
            from PagoModel pago
            join pago.pedido pedido
            left join pedido.cliente cliente
            left join pedido.mesa mesa
            where upper(pago.estadoPago) = 'APROBADO'
            order by pago.fecha desc, pago.idpago desc
            """)
    List<PagoResumenCobranza> listarAprobadosParaCobranza();

    boolean existsByPedido_Idpedido(Integer idpedido);

    boolean existsByPedido_IdpedidoAndEstadoPagoIgnoreCase(Integer idpedido, String estadoPago);

    ArrayList<PagoModel> findByPedido_Idpedido(Integer idpedido);

    @Query("select p from PagoModel p left join CajaCobroModel c on c.idpago=p.idpago where upper(p.estadoPago)='APROBADO' and coalesce(c.fecha,p.fecha)>=:desde and coalesce(c.fecha,p.fecha)<:hasta")
    List<PagoModel> aprobadosEntre(java.time.LocalDateTime desde, java.time.LocalDateTime hasta);

}
