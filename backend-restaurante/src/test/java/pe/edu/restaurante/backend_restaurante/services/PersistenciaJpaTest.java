package pe.edu.restaurante.backend_restaurante.services;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import jakarta.persistence.EntityManager;
import pe.edu.restaurante.backend_restaurante.BackendRestauranteApplication;
import pe.edu.restaurante.backend_restaurante.dto.CajaDatos.*;
import pe.edu.restaurante.backend_restaurante.dto.CancelacionDatos.*;
import pe.edu.restaurante.backend_restaurante.dto.RegistroPagoCobranza;
import pe.edu.restaurante.backend_restaurante.models.*;
import pe.edu.restaurante.backend_restaurante.repositories.*;
import pe.edu.restaurante.backend_restaurante.security.UsuarioPrincipal;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PersistenciaJpaTest {
    private ConfigurableApplicationContext contexto;
    private TransactionTemplate tx;
    private static BigDecimal d(String n) { return new BigDecimal(n); }
    private <T>T bean(Class<T> tipo) { return contexto.getBean(tipo); }
    @BeforeAll void iniciar() {
        System.setProperty("spring.devtools.restart.enabled","false");
        boolean mysql=Boolean.getBoolean("restaurante.jpa.test.mysql");
        var argumentos=new ArrayList<String>(List.of("--server.port=0", "--RESTAURANTE_IZIPAY_ENABLED=false", "--logging.level.root=WARN"));
        String database=System.getProperty("restaurante.jpa.test.database", "restaurante_jpa_prueba");
        if(mysql&&!database.matches("restaurante_jpa_prueba_[0-9a-f]{8}"))throw new IllegalArgumentException("Usa una base temporal de pruebas.");
        if(mysql)argumentos.addAll(List.of(
            "--spring.datasource.url=jdbc:mysql://127.0.0.1:13316/"+database+"?useSSL=false&allowPublicKeyRetrieval=true",
            "--spring.datasource.username=root", "--spring.datasource.password=", "--spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver",
            "--spring.jpa.database-platform=org.hibernate.dialect.MySQLDialect", "--spring.jpa.hibernate.ddl-auto=validate"));
        else argumentos.addAll(List.of(
            "--spring.datasource.url=jdbc:h2:mem:restaurante_jpa;MODE=MySQL;DB_CLOSE_DELAY=-1", "--spring.datasource.username=sa", "--spring.datasource.password=",
            "--spring.datasource.driver-class-name=org.h2.Driver", "--spring.jpa.database-platform=org.hibernate.dialect.H2Dialect", "--spring.jpa.hibernate.ddl-auto=create-drop"));
        contexto=new SpringApplication(BackendRestauranteApplication.class).run(argumentos.toArray(String[]::new));
        tx=new TransactionTemplate(bean(PlatformTransactionManager.class));
    }
    @AfterAll void cerrar() { if(contexto!=null)contexto.close(); }
    @AfterEach void limpiarSesion() { SecurityContextHolder.clearContext(); }
    private UsuarioModel usuario() {
        var u=new UsuarioModel();u.setNombre("Administrador");u.setLogin(UUID.randomUUID().toString());u.setClave("solo-prueba");
        bean(IUsuarioRepository.class).saveAndFlush(u);
        var principal=new UsuarioPrincipal(u.getIdusuario(),u.getNombre(),u.getLogin(),"",List.of("ADMINISTRADOR"),List.of());
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(principal,null,principal.getAuthorities()));
        return u;
    }
    @Test void correoDeCuentaSeGuardaYRequiereVerificacionTrasCambiarlo() {
        tx.execute(status -> {
            var u = usuario();
            var servicio = bean(CorreoCuentaService.class);
            assertEquals("", servicio.consultar(u.getIdusuario()).correo());
            var guardado = servicio.guardar(u.getIdusuario(), " PERSONAL@EXAMPLE.COM ");
            assertEquals("personal@example.com", guardado.correo());
            assertFalse(guardado.verificado());
            var repo = bean(IUsuarioRecuperacionRepository.class);
            var registro = repo.findById(u.getIdusuario()).orElseThrow();
            registro.setVerificado(true);
            registro.setTokenHash("e".repeat(64));
            registro.setVence(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(15));
            assertTrue(servicio.guardar(u.getIdusuario(), "personal@example.com").verificado());
            assertFalse(servicio.guardar(u.getIdusuario(), "nuevo@example.com").verificado());
            assertNull(registro.getTokenHash());
            assertNull(registro.getVence());
            var otro = usuario();
            assertThrows(IllegalArgumentException.class, () -> servicio.guardar(otro.getIdusuario(), "nuevo@example.com"));
            SecurityContextHolder.clearContext();
            assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> servicio.consultar(u.getIdusuario()));
            status.setRollbackOnly();return null;
        });
    }
    @Test void falloDeCorreoLiberaReintentoSinInvalidarUnTokenPosterior() {
        tx.execute(status -> {
            var u = usuario();
            bean(CorreoCuentaService.class).guardar(u.getIdusuario(), "reintento@example.com");
            var repo = bean(RecuperacionRepository.class);
            var cuenta = new RecuperacionRepository.Cuenta(u.getIdusuario(), "reintento@example.com");
            assertTrue(repo.guardar(cuenta, false, "a".repeat(64)));
            repo.falloEnvio(u.getIdusuario(), "b".repeat(64));
            assertFalse(repo.guardar(cuenta, false, "b".repeat(64)));
            repo.falloEnvio(u.getIdusuario(), "a".repeat(64));
            assertTrue(repo.guardar(cuenta, false, "b".repeat(64)));
            status.setRollbackOnly();return null;
        });
    }
    private EstadoPedidoModel estado(String nombre) {
        var repo=bean(IEstadoPedidoRepository.class);
        return repo.findByNombreIgnoreCase(nombre).orElseGet(()->{var e=new EstadoPedidoModel();e.setNombre(nombre);return repo.saveAndFlush(e);});
    }
    private PedidoModel pedido(String estado) {
        var categoria=new CategoriaModel();categoria.setNombre("Cafés");bean(ICategoriaRepository.class).saveAndFlush(categoria);
        var producto=new ProductoModel();producto.setNombre("Café");producto.setPrecio(d("12.00"));producto.setDisponible(true);producto.setCategoria(categoria);bean(IProductoRepository.class).saveAndFlush(producto);
        var mesa=new MesaModel();mesa.setNumero(100);mesa.setEstado("LIBRE");bean(IMesaRepository.class).saveAndFlush(mesa);
        var p=new PedidoModel();p.setFecha(LocalDateTime.now());p.setOrigenPedido("MESERO");p.setMesa(mesa);p.setEstado(estado(estado));
        var detalle=new DetallePedidoModel();detalle.setPedido(p);detalle.setProducto(producto);detalle.setCantidad(2);detalle.setPrecioUnitario(d("12.00"));p.getDetalles().add(detalle);
        return bean(IPedidoRepository.class).saveAndFlush(p);
    }
    @Test void cajaPagoYCierreSePersistenPorJpa() {
        tx.execute(status->{
            usuario();var p=pedido("ENTREGADO");estado("PAGADO");
            var caja=bean(CajaService.class);var turno=caja.abrir(new Apertura("Mañana",d("100.00"))).turno();
            var pago=bean(PagoService.class).registrarCobro(p.getIdpedido(),new RegistroPagoCobranza(RegistroPagoCobranza.Metodo.EFECTIVO,d("24.00"),d("30.00")));
            assertEquals(d("6.00"),pago.vuelto());assertEquals(d("124.00"),caja.estado().turno().esperado());
            caja.movimiento(new NuevoMovimiento(turno.id(),"RETIRO",d("4.00"),"Compra"));
            var cierre=caja.cerrar(new Cierre(turno.id(),d("120.00"),"",d("120.00")));
            assertEquals(d("0.00"),cierre.diferencia());assertEquals(d("24.00"),cierre.totales().total());
            var nuevo=caja.abrir(new Apertura("Tarde",d("50.00"))).turno();assertNotEquals(turno.id(),nuevo.id());
            assertEquals(d("120.00"),bean(CajaRepository.class).buscar(turno.id()).orElseThrow().esperado());
            var hoy=LocalDate.now();var estadisticas=bean(EstadisticasService.class).consultar(hoy,hoy,true);
            assertEquals(1,estadisticas.operaciones());assertEquals(d("24.00"),estadisticas.total());
            assertEquals(2,estadisticas.productos().getFirst().cantidad());status.setRollbackOnly();return null;
        });
    }
    @Test void cancelacionConHistorialYProductoPreparadoSePersistePorJpa() {
        tx.execute(status->{
            usuario();var p=pedido("EN_PREPARACION");estado("CANCELADO");var servicio=bean(CancelacionService.class);
            var r=servicio.solicitar(p.getIdpedido(),"Cliente se retiró por demora",null);
            assertEquals("SOLICITADA",r.estado());assertTrue(bean(CancelacionRepository.class).pendiente(p.getIdpedido()));
            r=servicio.resolver(r.id(),new Decision(true,"Confirmado con Cocina",List.of(new Preparado(p.getDetalles().getFirst().getIddetalle(),1))));
            assertEquals("CANCELADA",r.estado());assertEquals(1,r.productos().getFirst().preparados());
            assertEquals("CANCELADO",p.getEstado().getNombre());assertFalse(bean(CancelacionRepository.class).pendiente(p.getIdpedido()));
            assertEquals("LIBRE",bean(MesaService.class).listarMesaPorId(p.getMesa().getIdmesa()).orElseThrow().getEstado());
            status.setRollbackOnly();return null;
        });
    }
    @Test void intentoMixtoConservaDesgloseYPagoUnicoPorJpa() {
        tx.execute(status->{
            var u=usuario();var p=pedido("ENTREGADO");estado("PAGADO");bean(CajaService.class).abrir(new Apertura("Caja",d("0.00")));
            String id=UUID.randomUUID().toString().replace("-","");var repo=bean(IzipayIntentoRepository.class);
            repo.insertar(new IzipayIntentoRepository.Intento(id,p.getIdpedido(),"tx-"+id,"o"+id.substring(0,10),d("14.00"),"CREANDO","4006089",true,u.getIdusuario(),null,null,LocalDateTime.now(),d("10.00"),d("20.00")));
            bean(CajaService.class).reservarIntento(id);repo.preparado(id);
            assertTrue(repo.hayPagoActivo(p.getIdpedido()));
            var actual=bean(CajaService.class).estado();assertEquals(1,actual.pendientes().size());
            assertThrows(IllegalStateException.class,()->bean(CajaService.class).cerrar(new Cierre(actual.turno().id(),d("0.00"),"",d("0.00"))));
            assertThrows(IllegalStateException.class,()->bean(CancelacionService.class).solicitar(p.getIdpedido(),"Tiene pago pendiente",null));
            var pago=bean(PagoService.class).registrarCobroMixto(p.getIdpedido(),d("14.00"),d("10.00"),d("20.00"),u.getIdusuario());
            repo.aprobado(id,pago.idpago(),"proveedor-"+id);
            assertFalse(repo.hayPagoActivo(p.getIdpedido()));assertEquals(d("24.00"),repo.porPago(pago.idpago()).orElseThrow().total());
            var totales=bean(CajaService.class).estado().turno().totales();assertEquals(d("10.00"),totales.efectivo());assertEquals(d("24.00"),totales.total());
            var hoy=LocalDate.now();var estadisticas=bean(EstadisticasService.class).consultar(hoy,hoy,true);
            assertEquals(1,estadisticas.operaciones());assertEquals(d("10.00"),estadisticas.medios().get(0).monto());assertEquals(d("14.00"),estadisticas.medios().get(1).monto());
            assertEquals(0,bean(EstadisticasService.class).consultar(hoy,hoy,false).operaciones());
            status.setRollbackOnly();return null;
        });
    }
    @Test void recuperacionConsumeTokenUnaVezYRespetaEsperaPorJpa() {
        tx.execute(status->{
            var u=usuario();var r=new UsuarioRecuperacionModel();r.setUsuario(u);r.setCorreo("prueba@example.test");r.setVerificado(true);
            bean(IUsuarioRecuperacionRepository.class).saveAndFlush(r);var repo=bean(RecuperacionRepository.class);
            var cuenta=repo.buscar(u.getLogin()).orElseThrow();String hash="a".repeat(64);
            assertTrue(repo.guardar(cuenta,true,hash));assertFalse(repo.guardar(cuenta,true,"b".repeat(64)));
            assertEquals(u.getIdusuario(),repo.titular(hash));assertTrue(repo.consumir(u.getIdusuario(),hash));assertFalse(repo.consumir(u.getIdusuario(),hash));
            assertNull(repo.titular(hash));status.setRollbackOnly();return null;
        });
    }
    @Test void bloqueoDeCajaSerializaTransacciones() throws Exception {
        var executor=java.util.concurrent.Executors.newSingleThreadExecutor();
        var iniciado=new java.util.concurrent.CountDownLatch(1);var adquirido=new java.util.concurrent.CountDownLatch(1);
        var futuro=new java.util.concurrent.atomic.AtomicReference<java.util.concurrent.Future<?>>();
        try {
            tx.execute(status->{
                bean(CajaService.class).bloquear();
                futuro.set(executor.submit(()->{iniciado.countDown();tx.execute(s->{bean(CajaService.class).bloquear();adquirido.countDown();return null;});}));
                try {assertTrue(iniciado.await(3,java.util.concurrent.TimeUnit.SECONDS));assertFalse(adquirido.await(200,java.util.concurrent.TimeUnit.MILLISECONDS));}
                catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException(e);}
                return null;
            });
            futuro.get().get(5,java.util.concurrent.TimeUnit.SECONDS);assertEquals(0,adquirido.getCount());
        } finally {executor.shutdownNow();}
    }
}
