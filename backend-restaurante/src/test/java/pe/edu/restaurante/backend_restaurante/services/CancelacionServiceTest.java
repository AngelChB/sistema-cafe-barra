package pe.edu.restaurante.backend_restaurante.services;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.function.BiFunction;
import org.junit.jupiter.api.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import pe.edu.restaurante.backend_restaurante.dto.CancelacionDatos.*;
import pe.edu.restaurante.backend_restaurante.dto.CajaDatos.*;
import pe.edu.restaurante.backend_restaurante.models.*;
import pe.edu.restaurante.backend_restaurante.repositories.*;
import pe.edu.restaurante.backend_restaurante.security.UsuarioPrincipal;

class CancelacionServiceTest {
    private CancelacionesMemoria repo;
    private PedidoModel pedido;
    private final ArrayList<PagoModel> pagos=new ArrayList<>();
    private CancelacionService servicio;
    private PedidoService cocina;
    private int historias,ocupacion;
    private boolean activo;
    private static BigDecimal d(String x){return new BigDecimal(x);}
    @SuppressWarnings("unchecked") private <T>T proxy(Class<T> c,BiFunction<String,Object[],Object> fn){return (T)Proxy.newProxyInstance(c.getClassLoader(),new Class<?>[]{c},(o,m,a)->fn.apply(m.getName(),a));}
    private EstadoPedidoModel estado(String nombre){var e=new EstadoPedidoModel();e.setIdestado(1);e.setNombre(nombre);return e;}
    private void login(String rol){var u=new UsuarioPrincipal(1,rol,"test","",List.of(rol),List.of());SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(u,null,u.getAuthorities()));}
    @BeforeEach void preparar(){
        login("MESERO");repo=new CancelacionesMemoria();pedido=new PedidoModel();pedido.setIdpedido(10);pedido.setEstado(estado("PENDIENTE"));
        var producto=new ProductoModel();producto.setNombre("Plato");var linea=new DetallePedidoModel();linea.setIddetalle(20);linea.setProducto(producto);linea.setCantidad(2);linea.setPrecioUnitario(d("12.00"));pedido.getDetalles().add(linea);
        var pr=proxy(IPedidoRepository.class,(m,a)->switch(m){case "findByIdForUpdate"->Optional.of(pedido);case "save"->a[0];default->throw new AssertionError(m);});
        var pa=proxy(IPagoRepository.class,(m,a)->switch(m){case "findByPedido_Idpedido"->pagos;case "existsByPedido_Idpedido"->!pagos.isEmpty();case "save"->a[0];default->throw new AssertionError(m);});
        var es=proxy(IEstadoPedidoRepository.class,(m,a)->Optional.of(estado((String)a[0])));
        var hi=proxy(IPedidoEstadoRepository.class,(m,a)->{historias++;return a[0];});
        var us=proxy(IUsuarioRepository.class,(m,a)->new UsuarioModel());
        var iz=new IzipayIntentoRepository(null,null){@Override public boolean hayPagoActivo(int id){return activo;}};
        var mesas=new MesaService(){@Override public void bloquearMesas(MesaModel... m){}@Override public void actualizarOcupacion(MesaModel...m){ocupacion++;}};
        var caja=new CajaService(null,null){@Override public void bloquear(){}};
        servicio=new CancelacionService(repo,pr,pa,es,hi,us,iz,mesas,caja);
        cocina=new PedidoService();ReflectionTestUtils.setField(cocina,"pedidoRepository",pr);ReflectionTestUtils.setField(cocina,"cancelaciones",repo);
    }
    @AfterEach void limpiar(){SecurityContextHolder.clearContext();}
    private Registro solicitar(){return servicio.solicitar(10,"Cliente se retiró por demora",null);}
    private Decision autorizar(int qty){return new Decision(true,"Confirmado con Cocina",List.of(new Preparado(20,qty)));}
    @Test void pendienteCancelaConMotivoHistorialYMesaSinBorrar(){var r=solicitar();assertEquals("CANCELADA",r.estado());assertEquals("CANCELADO",pedido.getEstado().getNombre());assertEquals(0,r.productos().getFirst().preparados());assertEquals(1,historias);assertEquals(1,ocupacion);}
    @Test void enPreparacionRequiereAdminYPausaCocinaHastaResolver(){pedido.setEstado(estado("EN_PREPARACION"));assertEquals("SOLICITADA",solicitar().estado());assertThrows(IllegalStateException.class,()->cocina.actualizarEstadoCocina(10,3));assertThrows(AccessDeniedException.class,()->servicio.resolver(1,autorizar(1)));assertThrows(IllegalStateException.class,this::solicitar);login("ADMINISTRADOR");var r=servicio.resolver(1,autorizar(1));assertEquals("CANCELADA",r.estado());assertEquals(1,r.productos().getFirst().preparados());assertFalse(repo.pendiente(10));assertThrows(IllegalStateException.class,()->servicio.resolver(1,autorizar(1)));}
    @Test void meseroYAdministradorCancelanQrYPendientesConHistorial() {
        for(String rol:List.of("MESERO","ADMINISTRADOR")) {
            login(rol);
            for(String inicial:List.of("POR_CONFIRMAR","PENDIENTE")) {
                pedido.setEstado(estado(inicial));var r=solicitar();
                assertEquals("CANCELADA",r.estado());assertEquals(rol,r.solicitadoPor());
                assertEquals("CANCELADO",pedido.getEstado().getNombre());
            }
        }
        assertEquals(4,historias);
    }
    @Test void rechazarConservaPedidoYPermiteUnaNuevaSolicitud(){pedido.setEstado(estado("LISTO"));solicitar();login("ADMINISTRADOR");assertEquals("RECHAZADA",servicio.resolver(1,new Decision(false,"Cliente continúa",null)).estado());assertEquals("LISTO",pedido.getEstado().getNombre());assertFalse(repo.pendiente(10));assertEquals("SOLICITADA",solicitar().estado());}
    @Test void validaMotivoPreparadosYRoles(){assertThrows(IllegalArgumentException.class,()->servicio.solicitar(10," ",null));pedido.setEstado(estado("LISTO"));solicitar();login("ADMINISTRADOR");for(int qty:List.of(-1,3))assertThrows(IllegalArgumentException.class,()->servicio.resolver(1,autorizar(qty)));assertThrows(IllegalArgumentException.class,()->servicio.resolver(1,new Decision(true,"Revisado",List.of())));login("COCINERO");assertThrows(AccessDeniedException.class,this::solicitar);}
    @Test void noCancelaSiIzipayAunPuedeAprobar(){activo=true;assertThrows(IllegalStateException.class,this::solicitar);assertTrue(repo.registros.isEmpty());}
    @Test void bloqueaPagadosParaMeseroYAdministradorSinCrearSolicitud(){
        pedido.setEstado(estado("PAGADO"));
        for(String rol:List.of("MESERO","ADMINISTRADOR")) {
            login(rol);assertThrows(IllegalStateException.class,this::solicitar);assertTrue(repo.registros.isEmpty());
        }
        assertEquals("PAGADO",pedido.getEstado().getNombre());assertEquals(0,historias);
    }
    @Test void bloqueaPagoRegistradoAunqueEstadoEsteDesactualizado(){
        pedido.setEstado(estado("ENTREGADO"));var pago=new PagoModel();pago.setEstadoPago("APROBADO");pagos.add(pago);
        assertThrows(IllegalStateException.class,this::solicitar);assertTrue(repo.registros.isEmpty());
    }
    @Test void solicitudAntiguaNoAutorizaCancelarSiAhoraTienePago(){
        pedido.setEstado(estado("ENTREGADO"));solicitar();login("ADMINISTRADOR");
        var pago=new PagoModel();pago.setEstadoPago("APROBADO");pagos.add(pago);
        assertThrows(IllegalStateException.class,()->servicio.resolver(1,autorizar(2)));
        assertEquals("ENTREGADO",pedido.getEstado().getNombre());assertEquals("SOLICITADA",repo.buscar(1).orElseThrow().estado());
        assertEquals("RECHAZADA",servicio.resolver(1,new Decision(false,"Tiene un pago registrado",null)).estado());
    }
    @Test void fotoValidaSeReescribeYArchivoFalsoSeRechaza()throws Exception{assertThrows(IllegalArgumentException.class,()->CancelacionService.validarFoto(new MockMultipartFile("foto","f.png","image/png",new byte[]{1,2,3})));var salida=new java.io.ByteArrayOutputStream();javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(2,2,java.awt.image.BufferedImage.TYPE_INT_RGB),"png",salida);var r=servicio.solicitar(10,"Cliente se retiró",new MockMultipartFile("foto","f.png","image/png",salida.toByteArray()));assertTrue(r.evidencia());assertNotNull(javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(servicio.evidencia(1))));}
}
