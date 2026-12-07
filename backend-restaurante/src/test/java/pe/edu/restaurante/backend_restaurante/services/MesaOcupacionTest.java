package pe.edu.restaurante.backend_restaurante.services;

import static org.junit.jupiter.api.Assertions.*;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.BiFunction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import pe.edu.restaurante.backend_restaurante.models.*;
import pe.edu.restaurante.backend_restaurante.repositories.*;
import pe.edu.restaurante.backend_restaurante.dto.RegistroPagoCobranza;
import pe.edu.restaurante.backend_restaurante.security.UsuarioPrincipal;

class MesaOcupacionTest {
    private final Map<Integer, MesaModel> mesas = new LinkedHashMap<>();
    private final Map<Integer, PedidoModel> pedidos = new LinkedHashMap<>();
    private final Map<Integer, PagoModel> pagos = new LinkedHashMap<>();
    private final List<Integer> bloqueadas = new ArrayList<>();
    private final List<PedidoEstadoModel> historial = new ArrayList<>();
    private MesaService mesaService;
    private PedidoService pedidoService;
    private PagoService pagoService;
    private CancelacionService cancelacionService;

    @SuppressWarnings("unchecked")
    private <T> T repo(Class<T> tipo, BiFunction<String,Object[],Object> llamada) {
        return (T) Proxy.newProxyInstance(tipo.getClassLoader(),new Class<?>[]{tipo},
                (obj,metodo,args) -> llamada.apply(metodo.getName(),args));
    }

    private boolean abierto(PedidoModel p) {
        return !Set.of("POR_CONFIRMAR","PAGADO","CANCELADO").contains(p.getEstado().getNombre());
    }

    private EstadoPedidoModel estado(String nombre) {
        var estado = new EstadoPedidoModel();
        estado.setIdestado(List.of("PENDIENTE","EN_PREPARACION","LISTO","ENTREGADO","PAGADO","CANCELADO","POR_CONFIRMAR","EN_CAMINO").indexOf(nombre)+1);
        estado.setNombre(nombre); return estado;
    }

    private PedidoModel pedido(int id, int mesa, String estado) {
        var p = new PedidoModel(); p.setIdpedido(id); p.setMesa(mesas.get(mesa));
        p.setEstado(estado(estado)); p.setOrigenPedido("QR");
        var producto = new ProductoModel(); producto.setIdproducto(1); producto.setNombre("Producto"); producto.setDisponible(true); producto.setPrecio(new BigDecimal("8.00"));
        var detalle = new DetallePedidoModel(); detalle.setIddetalle(id); detalle.setProducto(producto); detalle.setCantidad(1); detalle.setPrecioUnitario(new BigDecimal("8.00"));
        p.getDetalles().add(detalle); pedidos.put(id,p); return p;
    }

    @BeforeEach void preparar() {
        for (int i=1;i<=2;i++) {
            var m=new MesaModel(); m.setIdmesa(i); m.setNumero(i); m.setEstado("LIBRE"); mesas.put(i,m);
        }
        var autor=new UsuarioPrincipal(9,"Admin","admin","",List.of("ADMINISTRADOR"),List.of());
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(autor,null,autor.getAuthorities()));
        var usuario=new UsuarioModel(); usuario.setIdusuario(9);
        var repoMesa=repo(IMesaRepository.class,(metodo,args)->switch(metodo) {
            case "findAll" -> new ArrayList<>(mesas.values());
            case "findById" -> Optional.ofNullable(mesas.get(args[0]));
            case "findByIdForUpdate" -> { bloqueadas.add((Integer)args[0]); yield Optional.ofNullable(mesas.get(args[0])); }
            case "actualizarEstadoOcupacion" -> { mesas.get(args[0]).setEstado((String)args[1]); yield 1; }
            case "existsByNumeroAndIdmesaNot", "existsByNumero" -> false;
            case "save" -> args[0];
            default -> throw new AssertionError(metodo);
        });
        var repoPedido=repo(IPedidoRepository.class,(metodo,args)->switch(metodo) {
            case "findById", "findByIdForUpdate" -> Optional.ofNullable(pedidos.get(args[0]));
            case "contarPedidosAbiertosEnMesa" -> pedidos.values().stream().filter(p->p.getMesa()!=null && p.getMesa().getIdmesa().equals(args[0]) && abierto(p)).count();
            case "listarMesasConPedidosAbiertos" -> pedidos.values().stream().filter(p->p.getMesa()!=null && abierto(p)).map(p->p.getMesa().getIdmesa()).distinct().toList();
            case "save" -> { var p=(PedidoModel)args[0]; if(p.getIdpedido()==null) p.setIdpedido(100); pedidos.put(p.getIdpedido(),p); yield p; }
            case "delete" -> { pedidos.remove(((PedidoModel)args[0]).getIdpedido()); yield null; }
            case "flush" -> null;
            default -> throw new AssertionError(metodo);
        });
        var repoPago=repo(IPagoRepository.class,(metodo,args)->switch(metodo) {
            case "existsByPedido_Idpedido" -> pagos.values().stream().anyMatch(p->p.getPedido().getIdpedido().equals(args[0]));
            case "save" -> {var p=(PagoModel)args[0]; p.setIdpago(pagos.size()+1); pagos.put(p.getIdpago(),p); yield p;}
            default -> throw new AssertionError(metodo);
        });
        var repoEstado=repo(IEstadoPedidoRepository.class,(metodo,args)->Optional.of(
                metodo.equals("findById") ? estado(List.of("PENDIENTE","EN_PREPARACION","LISTO","ENTREGADO","PAGADO","CANCELADO","POR_CONFIRMAR","EN_CAMINO").get((Integer)args[0]-1)) : estado((String)args[0])));
        var repoHistorial=repo(IPedidoEstadoRepository.class,(metodo,args)-> { if(metodo.equals("save")) { historial.add((PedidoEstadoModel)args[0]); return args[0]; } return false; });
        var repoUsuario=repo(IUsuarioRepository.class,(metodo,args)->usuario);
        mesaService=new MesaService();
        ReflectionTestUtils.setField(mesaService,"mesaRepository",repoMesa);
        ReflectionTestUtils.setField(mesaService,"pedidoRepository",repoPedido);
        pedidoService=new PedidoService();
        ReflectionTestUtils.setField(pedidoService,"mesaService",mesaService);
        ReflectionTestUtils.setField(pedidoService,"mesaRepository",repoMesa);
        ReflectionTestUtils.setField(pedidoService,"pedidoRepository",repoPedido);
        ReflectionTestUtils.setField(pedidoService,"pagoRepository",repoPago);
        ReflectionTestUtils.setField(pedidoService,"estadoPedidoRepository",repoEstado);
        ReflectionTestUtils.setField(pedidoService,"pedidoEstadoRepository",repoHistorial);
        ReflectionTestUtils.setField(pedidoService,"usuarioRepository",repoUsuario);
        ReflectionTestUtils.setField(pedidoService,"comprobanteRepository",repo(IComprobanteRepository.class,(metodo,args)->false));
        ReflectionTestUtils.setField(pedidoService,"productoRepository",repo(IProductoRepository.class,(metodo,args)-> {
            var p=new ProductoModel();p.setIdproducto(1);p.setDisponible(true);p.setPrecio(new BigDecimal("8.00"));return Optional.of(p);
        }));
        var cancelaciones = new CancelacionesMemoria();
        var cajaCancelacion = new CajaService(null, null) { @Override public void bloquear() {} };
        var intentosCancelacion = new IzipayIntentoRepository(null, null) { @Override public boolean hayPagoActivo(int id) { return false; } };
        cancelacionService = new CancelacionService(cancelaciones, repoPedido, repoPago, repoEstado,
            repoHistorial, repoUsuario, intentosCancelacion, mesaService, cajaCancelacion);
        pagoService=new PagoService();
        ReflectionTestUtils.setField(pagoService,"mesaService",mesaService);
        ReflectionTestUtils.setField(pagoService,"pedidoRepository",repoPedido);
        ReflectionTestUtils.setField(pagoService,"pagoRepository",repoPago);
        ReflectionTestUtils.setField(pagoService,"estadoPedidoRepository",repoEstado);
        ReflectionTestUtils.setField(pagoService,"historialRepository",repoHistorial);
        ReflectionTestUtils.setField(pagoService,"usuarioRepository",repoUsuario);
    }

    @AfterEach void cerrar() { SecurityContextHolder.clearContext(); }

    @Test void muestraPedidosAntiguosSinModificarLaMesaDesdeGet() {
        pedido(1,1,"ENTREGADO");
        assertEquals("OCUPADA",mesaService.listarMesas().getFirst().getEstado());
        assertEquals("LIBRE",mesas.get(1).getEstado());
        assertEquals("OCUPADA",mesaService.listarMesaPorId(1).orElseThrow().getEstado());
    }
    @Test void qrSinConfirmarYPedidosTerminadosNoOcupan() {
        pedido(1,1,"POR_CONFIRMAR"); pedido(2,1,"PAGADO"); pedido(3,1,"CANCELADO");
        assertEquals("LIBRE",mesaService.listarMesas().getFirst().getEstado());
    }
    @Test void registrarPedidoInternoOcupaLaMesa() {
        var datos=pedido(1,1,"PENDIENTE"); pedidos.clear(); datos.setOrigenPedido("MESERO");
        pedidoService.nuevoPedido(datos,true);
        assertEquals("OCUPADA",mesas.get(1).getEstado());
    }
    @Test void aceptarQrOcupaLaMesa() {
        pedido(1,1,"POR_CONFIRMAR"); pedidoService.confirmarSolicitudQr(1);
        assertEquals("OCUPADA",mesas.get(1).getEstado());
        assertEquals("PENDIENTE",pedidos.get(1).getEstado().getNombre());
    }
    @Test void rechazarQrNoLiberaOtroPedido() {
        pedido(1,1,"POR_CONFIRMAR"); pedido(2,1,"ENTREGADO"); cancelacionService.solicitar(1,"Cliente se retiró",null);
        assertEquals("OCUPADA",mesas.get(1).getEstado());
    }
    @Test void cancelarSoloLiberaTrasElUltimoPedidoAbierto() {
        pedido(1,1,"PENDIENTE");pedido(2,1,"PENDIENTE");
        cancelacionService.solicitar(1,"Cliente se retiró",null); assertEquals("OCUPADA",mesas.get(1).getEstado());
        cancelacionService.solicitar(2,"Cliente se retiró",null); assertEquals("LIBRE",mesas.get(1).getEstado());
    }
    @Test void crearIgnoraPrecioManipuladoEnNavegador() {
        var datos=pedido(1,1,"PENDIENTE"); pedidos.clear();
        datos.getDetalles().getFirst().setPrecioUnitario(new BigDecimal("0.01"));
        var creado=pedidoService.nuevoPedido(datos,true);
        assertEquals(new BigDecimal("8.00"),creado.getDetalles().getFirst().getPrecioUnitario());
    }
    @Test void editarDetallesUsaPrecioDeCatalogo() {
        pedido(1,1,"PENDIENTE"); var datos=new PedidoModel();
        var detalle=new DetallePedidoModel();var producto=new ProductoModel();producto.setIdproducto(1);
        detalle.setProducto(producto);detalle.setCantidad(2);detalle.setPrecioUnitario(new BigDecimal("0.01"));
        datos.getDetalles().add(detalle);
        var guardado=pedidoService.actualizarPedido(1,datos);
        assertEquals(new BigDecimal("8.00"),guardado.getDetalles().getFirst().getPrecioUnitario());
        assertEquals(2,guardado.getDetalles().getFirst().getCantidad());
    }
    private void cobrar(int id) {
        pagoService.registrarCobro(id,new RegistroPagoCobranza(RegistroPagoCobranza.Metodo.EFECTIVO,new BigDecimal("8.00"),new BigDecimal("10.00")));
    }
    @Test void cobrarSoloLiberaTrasElUltimoPedidoAbierto() {
        pedido(1,1,"ENTREGADO");pedido(2,1,"ENTREGADO");
        cobrar(1);assertEquals("OCUPADA",mesas.get(1).getEstado());
        cobrar(2);assertEquals("LIBRE",mesas.get(1).getEstado());
        assertEquals(2,pagos.size());
    }
    @Test void cobroInvalidoNoLiberaNiRegistraPago() {
        pedido(1,1,"ENTREGADO");mesaService.actualizarOcupacion(mesas.get(1));
        assertThrows(IllegalStateException.class,()->pagoService.registrarCobro(1,
                new RegistroPagoCobranza(RegistroPagoCobranza.Metodo.TARJETA,new BigDecimal("9.00"),null)));
        assertEquals("OCUPADA",mesas.get(1).getEstado());assertTrue(pagos.isEmpty());
    }
    @Test void cocinaMantieneOcupacionHastaDespuesDeEntregar() {
        pedido(1,1,"PENDIENTE");
        for(String nombre:List.of("EN_PREPARACION","LISTO","EN_CAMINO")) {
            pedidoService.actualizarEstadoCocina(1,estado(nombre).getIdestado());
            assertEquals("OCUPADA",mesas.get(1).getEstado());
        }
    }
    @Test void elMeseroConfirmaEntregaSinLiberarMesaYDespuesSePuedeCobrar() {
        pedido(1,1,"EN_CAMINO");
        var autor = new UsuarioPrincipal(9,"Mesero","mesero","",List.of("MESERO"),List.of());
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(autor,null,autor.getAuthorities()));
        assertEquals("ENTREGADO",pedidoService.confirmarEntrega(1).getEstado().getNombre());
        assertEquals("ENTREGADO",historial.getLast().getEstado().getNombre());
        assertEquals(9,historial.getLast().getUsuario().getIdusuario());
        assertEquals("OCUPADA",mesas.get(1).getEstado());
        assertThrows(IllegalStateException.class,()->pedidoService.confirmarEntrega(1));
        cobrar(1);
        assertEquals("PAGADO",pedidos.get(1).getEstado().getNombre());
        assertEquals("LIBRE",mesas.get(1).getEstado());
    }
    @Test void cocinaSoloEnviaYNoPuedeSaltarAEntregado() {
        pedido(1,1,"LISTO");
        assertThrows(IllegalStateException.class,()->pedidoService.actualizarEstadoCocina(1,estado("ENTREGADO").getIdestado()));
        assertEquals("LISTO",pedidos.get(1).getEstado().getNombre());
        assertEquals("EN_CAMINO",pedidoService.actualizarEstadoCocina(1,estado("EN_CAMINO").getIdestado()).getEstado().getNombre());
        assertThrows(IllegalStateException.class,()->pedidoService.actualizarEstadoCocina(1,estado("ENTREGADO").getIdestado()));
    }
    @Test void otrosRolesNoPuedenConfirmarEntrega() {
        pedido(1,1,"EN_CAMINO");
        for(String rol:List.of("COCINERO","CAJERO")) {
            var autor=new UsuarioPrincipal(9,"Personal","personal","",List.of(rol),List.of());
            SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(autor,null,autor.getAuthorities()));
            assertThrows(org.springframework.security.access.AccessDeniedException.class,()->pedidoService.confirmarEntrega(1));
        }
        SecurityContextHolder.clearContext();
        assertThrows(org.springframework.security.access.AccessDeniedException.class,()->pedidoService.confirmarEntrega(1));
        assertEquals("EN_CAMINO",pedidos.get(1).getEstado().getNombre());
    }
    @Test void entregaExigeSalidaPreviaDeCocina() {
        for(String nombre:List.of("POR_CONFIRMAR","PENDIENTE","EN_PREPARACION","LISTO","ENTREGADO","PAGADO","CANCELADO")) {
            pedido(1,1,nombre);
            assertThrows(IllegalStateException.class,()->pedidoService.confirmarEntrega(1));
            assertEquals(nombre,pedidos.get(1).getEstado().getNombre());
        }
    }
    @Test void ningunaApiDeCobroPermiteCobrarAntesDeLaEntrega() {
        for(String nombre:List.of("PENDIENTE","LISTO","EN_CAMINO")) {
            var pedido=pedido(1,1,nombre);
            assertThrows(IllegalStateException.class,()->cobrar(1));
            var datos=new PagoModel();datos.setPedido(pedido);datos.setMonto(new BigDecimal("8.00"));
            datos.setMetodoPago("EFECTIVO");datos.setEstadoPago("APROBADO");
            assertThrows(IllegalStateException.class,()->pagoService.nuevoPago(datos));
            assertEquals(nombre,pedido.getEstado().getNombre());
        }
        assertTrue(pagos.isEmpty());
    }
    @Test void administradorTampocoFuerzaEntregaConEdicionGeneral() {
        pedido(1,1,"LISTO");
        var datos=new PedidoModel();datos.setEstado(estado("ENTREGADO"));
        assertThrows(IllegalStateException.class,()->pedidoService.actualizarPedido(1,datos));
        assertEquals("LISTO",pedidos.get(1).getEstado().getNombre());
    }
    @Test void trasladoRecalculaAmbasMesasConBloqueoOrdenado() {
        pedido(1,2,"PENDIENTE");var datos=new PedidoModel();datos.setMesa(mesas.get(1));
        pedidoService.actualizarPedido(1,datos);
        assertEquals("OCUPADA",mesas.get(1).getEstado());assertEquals("LIBRE",mesas.get(2).getEstado());
        assertEquals(List.of(1,2),bloqueadas.subList(0,2));
    }
    @Test void borrarPedidoAntiguoSinHistorialRecalculaMesa() {
        pedido(1,1,"PENDIENTE");pedidoService.eliminarPedido(1);
        assertEquals("LIBRE",mesas.get(1).getEstado());assertTrue(pedidos.isEmpty());
    }
    @Test void noSePuedeForzarLibreUnaMesaConPedidosAbiertos() {
        pedido(1,1,"PENDIENTE");var datos=new MesaModel();datos.setNumero(1);datos.setEstado("LIBRE");
        assertEquals("OCUPADA",mesaService.actualizarMesa(1,datos).getEstado());
    }
    @Test void noSePuedeRegistrarIzipayDesdeElFormularioManual() {
        var pedido=pedido(1,1,"ENTREGADO");
        assertThrows(IllegalArgumentException.class,()->pagoService.registrarCobro(1,
                new RegistroPagoCobranza(RegistroPagoCobranza.Metodo.IZIPAY,new BigDecimal("8.00"),null)));
        var datos=new PagoModel();datos.setPedido(pedido);datos.setMonto(new BigDecimal("8.00"));
        datos.setMetodoPago("IZIPAY");datos.setEstadoPago("APROBADO");
        assertThrows(IllegalArgumentException.class,()->pagoService.nuevoPago(datos));
        assertTrue(pagos.isEmpty());
    }
    @Test void elPagoPendienteDeIzipayBloqueaAmbasRutasDeCobroManual() {
        var pedido=pedido(1,1,"ENTREGADO");
        var bloqueo=new IzipayIntentoRepository(null,null) {
            @Override public boolean hayPagoActivo(int id) { return true; }
        };
        ReflectionTestUtils.setField(pagoService,"intentosIzipay",bloqueo);
        assertThrows(IllegalStateException.class,()->cobrar(1));
        var datos=new PagoModel();datos.setPedido(pedido);datos.setMonto(new BigDecimal("8.00"));
        datos.setMetodoPago("EFECTIVO");datos.setEstadoPago("APROBADO");
        assertThrows(IllegalStateException.class,()->pagoService.nuevoPago(datos));
        assertTrue(pagos.isEmpty());assertEquals("ENTREGADO",pedido.getEstado().getNombre());
    }
    @Test void mixtoCompletaUnSoloPagoConTotalHistorialYOcupacion() {
        var p=pedido(1,1,"ENTREGADO");p.getDetalles().clear();var linea=new DetallePedidoModel();linea.setCantidad(1);linea.setPrecioUnitario(new BigDecimal("25.00"));p.getDetalles().add(linea);
        var resultado=pagoService.registrarCobroMixto(1,new BigDecimal("15.00"),new BigDecimal("10.00"),new BigDecimal("20.00"),1);
        assertEquals("MIXTO",pagos.get(resultado.idpago()).getMetodoPago());assertEquals(new BigDecimal("25.00"),resultado.monto());
        assertEquals(new BigDecimal("10.00"),resultado.vuelto());assertEquals("PAGADO",p.getEstado().getNombre());
        assertEquals("PAGADO",historial.getLast().getEstado().getNombre());assertEquals("LIBRE",mesas.get(1).getEstado());
        assertThrows(IllegalStateException.class,()->pagoService.registrarCobroMixto(1,new BigDecimal("15.00"),new BigDecimal("10.00"),new BigDecimal("20.00"),1));
    }

    @Test void sinTurnoAbiertoNoSeRegistraUnCobro() {
        pedido(1,1,"ENTREGADO");
        ReflectionTestUtils.setField(pagoService,"caja",new CajaService(null,null){@Override public pe.edu.restaurante.backend_restaurante.dto.CajaDatos.Turno exigirAbierta(){throw new IllegalStateException("Caja cerrada");}});
        assertThrows(IllegalStateException.class,()->cobrar(1));assertTrue(pagos.isEmpty());
    }
    @Test void cobroAprobadoSeVinculaAlTurnoDentroDeLaOperacion() {
        pedido(1,1,"ENTREGADO");var registros=new ArrayList<Integer>();
        ReflectionTestUtils.setField(pagoService,"caja",new CajaService(null,null){
            @Override public pe.edu.restaurante.backend_restaurante.dto.CajaDatos.Turno exigirAbierta(){return null;}
            @Override public void registrar(PagoModel p){assertTrue(pagos.containsKey(p.getIdpago()));registros.add(p.getIdpago());}
        });
        cobrar(1);assertEquals(1,registros.size());assertEquals("PAGADO",pedidos.get(1).getEstado().getNombre());
    }

}
