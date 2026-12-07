package pe.edu.restaurante.backend_restaurante.repositories;

import java.util.List;
import java.util.Set;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;
import pe.edu.restaurante.backend_restaurante.dto.PedidoCobranza;
import pe.edu.restaurante.backend_restaurante.dto.EstadoPedidoQr;
import pe.edu.restaurante.backend_restaurante.dto.PedidoQrCabecera;
import pe.edu.restaurante.backend_restaurante.dto.LineaPedidoQr;
import pe.edu.restaurante.backend_restaurante.models.PedidoModel;

@Repository
public interface IPedidoRepository extends JpaRepository<PedidoModel, Integer> {

    @Query("select p from PedidoModel p where p.mesa.idmesa=:mesa and upper(trim(p.estado.nombre)) not in ('CANCELADO','PAGADO') order by p.idpedido")
    List<PedidoModel> buscarAbiertosDeMesa(@Param("mesa") Integer mesa);

    @Query("select p from PedidoModel p where p.cuentaMesa=:cuenta order by p.idpedido")
    List<PedidoModel> buscarPedidosDeCuenta(@Param("cuenta") Integer cuenta);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PedidoModel p where p.idpedido = :idpedido")
    Optional<PedidoModel> findByIdForUpdate(@Param("idpedido") Integer idpedido);

    @Query("select p from PedidoModel p where upper(trim(p.estado.nombre)) <> 'POR_CONFIRMAR'")
    List<PedidoModel> listarConfirmados();

    @Query("""
            select p from PedidoModel p
            where p.origenPedido = 'QR' and upper(trim(p.estado.nombre)) = 'POR_CONFIRMAR'
            order by p.fecha, p.idpedido
            """)
    List<PedidoModel> listarSolicitudesQr();

    @Query("""
            select new pe.edu.restaurante.backend_restaurante.dto.EstadoPedidoQr(p.idpedido, p.mesa.numero, p.estado.nombre)
            from PedidoModel p
            where p.idpedido = :idpedido and p.mesa.numero = :numeroMesa and p.origenPedido = 'QR'
            """)
    Optional<EstadoPedidoQr> consultarEstadoQr(
            @Param("numeroMesa") Integer numeroMesa, @Param("idpedido") Integer idpedido);

    @Query("""
            select new pe.edu.restaurante.backend_restaurante.dto.PedidoQrCabecera(p.idpedido, p.mesa.numero, p.fecha, p.estado.nombre)
            from PedidoModel p where p.idpedido in :propios and p.mesa.numero = :mesa and p.origenPedido = 'QR'
            order by p.fecha desc, p.idpedido desc
            """)
    List<PedidoQrCabecera> listarPropiosQr(
            @Param("mesa") Integer mesa, @Param("propios") Set<Integer> propios);

    @Query("""
            select new pe.edu.restaurante.backend_restaurante.dto.LineaPedidoQr(d.pedido.idpedido, d.producto.nombre, d.cantidad, d.precioUnitario)
            from DetallePedidoModel d where d.pedido.idpedido in :propios
            and d.pedido.mesa.numero = :mesa and d.pedido.origenPedido = 'QR'
            order by d.iddetalle
            """)
    List<LineaPedidoQr> listarLineasPropiasQr(
            @Param("mesa") Integer mesa, @Param("propios") Set<Integer> propios);

    String PENDIENTE_DE_COBRANZA = """
            upper(trim(p.estado.nombre)) = 'ENTREGADO'
            and not exists (select 1 from PagoModel pago where pago.pedido = p)
            """;

    @Query("""
            select new pe.edu.restaurante.backend_restaurante.dto.PedidoCobranza(
                p.idpedido, p.fecha, c.nombre, m.numero, p.origenPedido,
                sum(d.precioUnitario * d.cantidad))
            from PedidoModel p
            left join p.cliente c
            left join p.mesa m
            left join p.detalles d
            where
            """ + PENDIENTE_DE_COBRANZA + """
            group by p.idpedido, p.fecha, c.nombre, m.numero, p.origenPedido
            order by p.fecha desc, p.idpedido desc
            """)
    List<PedidoCobranza> listarPendientesDeCobranza();

    @Query("""
            select p from PedidoModel p
            left join fetch p.cliente
            left join fetch p.mesa
            left join fetch p.detalles d
            left join fetch d.producto
            where p.idpedido = :idpedido and
            """ + PENDIENTE_DE_COBRANZA)
    Optional<PedidoModel> buscarPendienteDeCobranza(@Param("idpedido") Integer idpedido);

    boolean existsByCliente_Idcliente(Integer idcliente);

    boolean existsByMesa_Idmesa(Integer idmesa);

    @Query("""
            select distinct p.mesa.idmesa from PedidoModel p
            where p.mesa is not null and upper(trim(p.estado.nombre))
                not in ('CANCELADO', 'PAGADO')
            """)
    List<Integer> listarMesasConPedidosAbiertos();

    @Query("""
            select count(p) from PedidoModel p where p.mesa.idmesa = :idmesa
            and upper(trim(p.estado.nombre)) not in ('CANCELADO', 'PAGADO')
            """)
    long contarPedidosAbiertosEnMesa(@Param("idmesa") Integer idmesa);

    boolean existsByEstado_Idestado(Integer idestado);

    boolean existsByMesero_Idmesero(Integer idmesero);

    boolean existsByCocinero_Idcocinero(Integer idcocinero);

}
