package pe.edu.restaurante.backend_restaurante.services;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.restaurante.backend_restaurante.dto.*;
import pe.edu.restaurante.backend_restaurante.models.*;
import pe.edu.restaurante.backend_restaurante.repositories.*;
import pe.edu.restaurante.backend_restaurante.security.UsuarioPrincipal;

@SpringBootTest(properties={
    "spring.datasource.url=jdbc:h2:mem:cuentas_mesa;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa","spring.datasource.password=","spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop","RESTAURANTE_IZIPAY_ENABLED=false","logging.level.root=WARN"
})
@Transactional
class CuentaMesaIntegrationTest {
    @Autowired PedidoService pedidos;
    @Autowired PagoService pagos;
    @Autowired CuentaMesaService cuentas;
    @Autowired CobranzaService cobranza;
    @Autowired CajaService caja;
    @Autowired CancelacionService cancelaciones;
    @Autowired EstadisticasService estadisticas;
    @Autowired PedidoEstadoService historial;
    @Autowired IzipayService online;
    @Autowired IMesaRepository mesas;
    @Autowired IPedidoRepository repoPedidos;
    @Autowired IProductoRepository productos;
    @Autowired ICategoriaRepository categorias;
    @Autowired IEstadoPedidoRepository estados;
    @Autowired IUsuarioRepository usuarios;
    @Autowired IPagoRepository repoPagos;
    @Autowired IClienteRepository clientes;
    @Autowired IzipayIntentoRepository intentos;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;
    MesaModel mesa;
    ProductoModel producto;
    UsuarioModel usuario;

    @BeforeEach void preparar() {
        for(var nombre:List.of("POR_CONFIRMAR","PENDIENTE","EN_PREPARACION","ENTREGADO","PAGADO","CANCELADO")) {
            var e=new EstadoPedidoModel();e.setNombre(nombre);estados.save(e);
        }
        mesa=new MesaModel();mesa.setNumero(101);mesa.setEstado("LIBRE");mesas.save(mesa);
        var categoria=new CategoriaModel();categoria.setNombre("Pruebas de cuenta");categorias.save(categoria);
        producto=new ProductoModel();producto.setNombre("Producto demo");producto.setPrecio(new BigDecimal("12.50"));
        producto.setDisponible(true);producto.setCategoria(categoria);productos.save(producto);
        usuario=new UsuarioModel();usuario.setLogin("admin-cuentas");usuario.setNombre("Administrador de prueba");usuario.setClave("hash-no-utilizado");usuarios.save(usuario);
        var principal=new UsuarioPrincipal(usuario.getIdusuario(),usuario.getNombre(),usuario.getLogin(),"",List.of("ADMINISTRADOR"),List.of());
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal,null,principal.getAuthorities()));
        em.flush();
        if(jdbc.queryForObject("SELECT COUNT(*) FROM caja_control WHERE id=1",Integer.class)==0)
            jdbc.update("INSERT INTO caja_control(id) VALUES (1)");
        caja.abrir(new CajaDatos.Apertura("Turno de prueba",BigDecimal.ZERO));
    }
    @AfterEach void limpiarSesion(){SecurityContextHolder.clearContext();}
    SolicitudPedidoQr datos(String nombre,String dni,Integer cuenta) {
        return new SolicitudPedidoQr(nombre,dni,"",List.of(new SolicitudPedidoQr.Linea(producto.getIdproducto(),1)),cuenta);
    }
    PedidoModel primero(){return pedidos.registrarSolicitudQr(101,datos("Cliente Inicial","12345678",null));}
    PedidoModel otro(Integer cuenta){return pedidos.registrarSolicitudQr(101,datos(null,null,cuenta));}
    void entregar(PedidoModel... grupo) {
        for(var p:grupo)p.setEstado(estados.findByNombreIgnoreCase("ENTREGADO").orElseThrow());
        em.flush();
    }
    String iniciarIntento(PedidoModel p,BigDecimal online,BigDecimal efectivo) {
        String id=UUID.randomUUID().toString().replace("-","");
        intentos.insertar(new IzipayIntentoRepository.Intento(id,p.getIdpedido(),id,"T"+id.substring(0,12),online,"CREANDO","demo",true,
                usuario.getIdusuario(),null,null,LocalDateTime.now(),efectivo,efectivo.add(new BigDecimal("5.00"))));
        caja.reservarIntento(id);return id;
    }

    @Test void primerDniSeComparteSinModificarPedidosAnteriores() {
        var a=primero();
        a.setEstado(estados.findByNombreIgnoreCase("EN_PREPARACION").orElseThrow());em.flush();
        var b=otro(a.getCuentaMesa());
        assertNotEquals(a.getIdpedido(),b.getIdpedido());
        assertEquals(a.getIdpedido(),b.getCuentaMesa());
        assertEquals(a.getCliente().getIdcliente(),b.getCliente().getIdcliente());
        assertEquals("EN_PREPARACION",a.getEstado().getNombre());
        assertEquals("POR_CONFIRMAR",b.getEstado().getNombre());
        assertEquals(1,clientes.count());
        assertTrue(cuentas.consultar(101).clienteRegistrado());
        assertEquals("OCUPADA",mesas.findById(mesa.getIdmesa()).orElseThrow().getEstado());
    }

    @Test void otroTelefonoNoReemplazaElClienteDeLaCuenta() {
        var a=primero();
        var b=pedidos.registrarSolicitudQr(101,datos("Otro nombre","87654321",null));
        assertEquals(a.getCliente().getIdcliente(),b.getCliente().getIdcliente());
        assertFalse(clientes.findByDni("87654321").isPresent());
    }

    @Test void unCobroYUnComprobanteIncluyenTodosLosPedidosYLiberanLaMesa() {
        var a=primero();var b=otro(a.getCuentaMesa());entregar(a,b);
        var lista=cobranza.listarPendientes();
        assertEquals(1,lista.size());assertEquals(0,new BigDecimal("25.00").compareTo(lista.getFirst().total()));
        assertEquals(List.of(a.getIdpedido(),b.getIdpedido()),lista.getFirst().pedidos());
        var pago=pagos.registrarCobro(a.getIdpedido(),new RegistroPagoCobranza(RegistroPagoCobranza.Metodo.EFECTIVO,new BigDecimal("25.00"),new BigDecimal("30.00")));
        em.flush();
        assertEquals(1,repoPagos.count());assertEquals("PAGADO",a.getEstado().getNombre());assertEquals("PAGADO",b.getEstado().getNombre());
        var comprobante=cobranza.consultarComprobante(a.getIdpedido(),pago.idpago());
        assertEquals(2,comprobante.detalle().lineas().size());
        assertEquals("Cliente Inicial",comprobante.detalle().pedido().cliente());
        assertEquals(0,new BigDecimal("25.00").compareTo(comprobante.totalPagado()));
        assertEquals("LIBRE",mesas.findById(mesa.getIdmesa()).orElseThrow().getEstado());
        assertFalse(cuentas.consultar(101).clienteRegistrado());
        assertEquals(1,cobranza.listarPagados().size());
        assertEquals(a.getCuentaMesa(),cobranza.listarPagados().getFirst().cuenta());
        var resumen=estadisticas.consultar(java.time.LocalDate.now(),java.time.LocalDate.now(),true);
        assertEquals(1,resumen.operaciones());
        assertEquals(2,resumen.productos().getFirst().cantidad());
        assertEquals(0,new BigDecimal("25.00").compareTo(resumen.productos().getFirst().importe()));
    }

    @Test void noSeCobraLaCuentaSiQuedanPedidosSinEntregar() {
        var a=primero();var b=otro(a.getCuentaMesa());entregar(a);
        assertTrue(cobranza.listarPendientes().isEmpty());
        assertEquals("CUENTA_PENDIENTE",online.estado(a.getIdpedido()).estado());
        assertThrows(IllegalStateException.class,()->pagos.registrarCobro(a.getIdpedido(),new RegistroPagoCobranza(RegistroPagoCobranza.Metodo.EFECTIVO,new BigDecimal("25.00"),new BigDecimal("25.00"))));
        assertEquals(0,repoPagos.count());assertEquals("POR_CONFIRMAR",b.getEstado().getNombre());
    }

    @Test void seRechazaCobrarOtraVezPorUnPedidoHermano() {
        var a=primero();var b=otro(a.getCuentaMesa());entregar(a,b);
        var datos=new RegistroPagoCobranza(RegistroPagoCobranza.Metodo.EFECTIVO,new BigDecimal("25.00"),new BigDecimal("25.00"));
        pagos.registrarCobro(a.getIdpedido(),datos);
        assertThrows(IllegalStateException.class,()->pagos.registrarCobro(b.getIdpedido(),datos));
        assertEquals(1,repoPagos.count());
    }

    @Test void unPagoEnCursoBloqueaNuevosPedidosEnTodaLaCuenta() {
        var a=primero();var b=otro(a.getCuentaMesa());entregar(a,b);
        iniciarIntento(b,new BigDecimal("25.00"),BigDecimal.ZERO);
        assertThrows(IllegalStateException.class,()->otro(a.getCuentaMesa()));
        assertThrows(IllegalStateException.class,()->cancelaciones.solicitar(a.getIdpedido(),"Cambio de prueba",null));
        assertEquals(2,repoPedidos.count());
    }

    @Test void elCobroMixtoVerificadoCubreTodaLaCuentaUnaSolaVez() {
        var a=primero();var b=otro(a.getCuentaMesa());entregar(a,b);
        var intento=iniciarIntento(b,new BigDecimal("15.00"),new BigDecimal("10.00"));
        var pago=pagos.registrarCobroMixto(b.getIdpedido(),new BigDecimal("15.00"),new BigDecimal("10.00"),new BigDecimal("15.00"),usuario.getIdusuario());
        intentos.aprobado(intento,pago.idpago(),"confirmacion-demo");
        var recibo=cobranza.consultarComprobante(b.getIdpedido(),pago.idpago());
        assertEquals(2,recibo.detalle().lineas().size());assertEquals(1,repoPagos.count());
        assertEquals(0,new BigDecimal("10.00").compareTo(recibo.efectivo()));
        assertEquals(0,new BigDecimal("15.00").compareTo(recibo.izipay()));
        assertFalse(cuentas.consultar(101).clienteRegistrado());
    }

    @Test void cancelarElPrimerPedidoNoCambiaElClienteMientrasLaCuentaSigueAbierta() {
        var a=primero();var b=otro(a.getCuentaMesa());
        cancelaciones.solicitar(a.getIdpedido(),"Pedido inicial por error",null);
        var c=otro(a.getCuentaMesa());
        assertEquals(a.getCliente().getIdcliente(),c.getCliente().getIdcliente());
        assertEquals(a.getCuentaMesa(),c.getCuentaMesa());
        assertEquals(2,cuentas.miembros(b).size());
    }

    @Test void laSiguienteVisitaExigeDatosNuevosYRechazaLaCuentaVieja() {
        var a=primero();entregar(a);
        pagos.registrarCobro(a.getIdpedido(),new RegistroPagoCobranza(RegistroPagoCobranza.Metodo.EFECTIVO,new BigDecimal("12.50"),new BigDecimal("12.50")));
        assertThrows(IllegalStateException.class,()->otro(a.getCuentaMesa()));
        assertThrows(IllegalArgumentException.class,()->otro(null));
        var nuevo=pedidos.registrarSolicitudQr(101,datos("Nueva visita","87654321",null));
        assertNotEquals(a.getCuentaMesa(),nuevo.getCuentaMesa());
        assertEquals("87654321",nuevo.getCliente().getDni());
        assertEquals(1,cuentas.miembros(nuevo).size());
    }

    @Test void noSePuedeReabrirNiMarcarPagadaUnaCuentaDesdeElHistorial() {
        var a=primero();entregar(a);
        var cambio=new PedidoEstadoModel();cambio.setPedido(a);
        cambio.setEstado(estados.findByNombreIgnoreCase("PAGADO").orElseThrow());
        assertThrows(IllegalStateException.class,()->historial.registrarCambio(cambio));
        assertEquals(0,repoPagos.count());
    }
}
