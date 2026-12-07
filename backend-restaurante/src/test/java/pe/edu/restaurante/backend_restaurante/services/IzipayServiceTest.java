package pe.edu.restaurante.backend_restaurante.services;

import static org.junit.jupiter.api.Assertions.*;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.*;
import org.springframework.transaction.support.SimpleTransactionStatus;
import pe.edu.restaurante.backend_restaurante.config.IzipayConfig;
import pe.edu.restaurante.backend_restaurante.dto.IzipayDatos.*;
import pe.edu.restaurante.backend_restaurante.dto.RegistroPagoCobranza;
import pe.edu.restaurante.backend_restaurante.models.*;
import pe.edu.restaurante.backend_restaurante.repositories.*;
import pe.edu.restaurante.backend_restaurante.repositories.IzipayIntentoRepository.Intento;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class IzipayServiceTest {
    private IzipayConfig config=new IzipayConfig(true,true,"1234567","test-api-key-at-least-16","test-only-hash-key","test-public-rsa","");
    private final JsonMapper json=JsonMapper.builder().build();
    private PedidoModel pedido;
    private Memoria memoria;
    private IzipayService servicio;
    private int cobros;
    private int tokens;
    private boolean hayPago;
    private boolean falloToken;
    private JsonNode consulta;

    private class Memoria extends IzipayIntentoRepository {
        final Map<String,Intento> datos=new LinkedHashMap<>();
        Memoria(){super(null,null);}
        @Override public Optional<Intento> activo(int id){return datos.values().stream().filter(i->i.idpedido()==id && Set.of("CREANDO","PENDIENTE").contains(i.estado())).findFirst();}
        @Override public Optional<Intento> ultimo(int id){return datos.values().stream().filter(i->i.idpedido()==id).reduce((a,b)->b);}
        @Override public Optional<Intento> buscar(String id){return Optional.ofNullable(datos.get(id));}
        @Override public Optional<Intento> porTransaccion(String id){return datos.values().stream().filter(i->i.transaccion().equals(id)).findFirst();}
        @Override public void insertar(Intento i){datos.put(i.id(),i);}
        void cambiar(String id,String estado,Integer pago,String ref){var i=datos.get(id);datos.put(id,new Intento(i.id(),i.idpedido(),i.transaccion(),i.orden(),i.monto(),estado,i.comercio(),i.sandbox(),i.idusuario(),pago,ref,i.creado(),i.efectivo(),i.recibido()));}
        @Override public void preparado(String id){cambiar(id,"PENDIENTE",null,null);}
        @Override public void errorInicio(String id){cambiar(id,"ERROR",null,null);}
        @Override public void rechazado(String id){if(Set.of("PENDIENTE","CREANDO").contains(datos.get(id).estado())) cambiar(id,"RECHAZADO",null,null);}
        @Override public void aprobado(String id,int pago,String ref){cambiar(id,"APROBADO",pago,ref);}
    }

    @BeforeEach void preparar(){
        cobros=0;tokens=0;hayPago=false;falloToken=false;
        pedido=new PedidoModel();pedido.setIdpedido(10);
        var estado=new EstadoPedidoModel();estado.setNombre("ENTREGADO");pedido.setEstado(estado);
        var linea=new DetallePedidoModel();linea.setCantidad(2);linea.setPrecioUnitario(new BigDecimal("12.50"));pedido.getDetalles().add(linea);
        memoria=new Memoria();
        var pedidos=(IPedidoRepository)Proxy.newProxyInstance(IPedidoRepository.class.getClassLoader(),new Class<?>[]{IPedidoRepository.class},(o,m,a)-> {
            if(Set.of("findById","findByIdForUpdate").contains(m.getName())) return (int)a[0]==10 ? Optional.of(pedido):Optional.empty();
            throw new AssertionError(m.getName());
        });
        var pagos=(IPagoRepository)Proxy.newProxyInstance(IPagoRepository.class.getClassLoader(),new Class<?>[]{IPagoRepository.class},(o,m,a)->hayPago);
        var pagoService=new PagoService(){@Override public RegistroPagoCobranza.Confirmacion registrarCobroIzipay(Integer id,BigDecimal monto,Integer autor){
            if(hayPago)throw new IllegalStateException("Ya pagado");
            cobros++;hayPago=true;pedido.getEstado().setNombre("PAGADO");
            return new RegistroPagoCobranza.Confirmacion(90,id,RegistroPagoCobranza.Metodo.IZIPAY,monto,BigDecimal.ZERO);
        }
        @Override public RegistroPagoCobranza.Confirmacion registrarCobroMixto(Integer id,BigDecimal online,BigDecimal efectivo,BigDecimal recibido,Integer autor){
            assertEquals(new BigDecimal("15.00"),online);assertEquals(new BigDecimal("10.00"),efectivo);assertEquals(77,autor);
            if(hayPago)throw new IllegalStateException("Ya pagado");cobros++;hayPago=true;pedido.getEstado().setNombre("PAGADO");
            return new RegistroPagoCobranza.Confirmacion(90,id,RegistroPagoCobranza.Metodo.MIXTO,online.add(efectivo),recibido.subtract(efectivo),efectivo,online);
        }};
        var cliente=new IzipayCliente(config){@Override public String token(Intento i){tokens++;if(falloToken)throw new IllegalStateException("Sin conexión");return "test-session-token";}
            @Override public JsonNode consultar(Intento i){return consulta;}};
        PlatformTransactionManager tx=new PlatformTransactionManager(){
            public TransactionStatus getTransaction(TransactionDefinition d){return new SimpleTransactionStatus();}
            public void commit(TransactionStatus s){} public void rollback(TransactionStatus s){}
        };
        servicio=new IzipayService(config,memoria,pedidos,pagos,pagoService,cliente,new IzipayFirma(config),tx);
    }
    private Sesion iniciar(){return servicio.iniciar(10,new Inicio(new BigDecimal("25.00")));}
    private Resultado firmado(Map<String,Object> datos) throws Exception {
        String body=json.writeValueAsString(datos);Mac mac=Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(config.hashKey.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
        return new Resultado(body,Base64.getEncoder().encodeToString(mac.doFinal(body.getBytes(StandardCharsets.UTF_8))),datos.get("transactionId").toString());
    }
    private Map<String,Object> datos(Sesion s,String monto,String moneda,String comercio,String orden,String codigo){
        var intento=memoria.buscar(s.intento()).orElseThrow();
        return Map.of("code",codigo,"transactionId",intento.transaccion(),"response",Map.of("merchant",Map.of("merchantCode",comercio),
                "order",List.of(Map.of("orderNumber",orden,"currency",moneda,"amount",monto,"uniqueId","provider-123",
                        "codeAuth","123456","stateMessage","Autorizado"))));
    }
    private Map<String,Object> aprobacion(Sesion s){return datos(s,"25.00","PEN",config.comercio,memoria.buscar(s.intento()).orElseThrow().orden(),"00");}

    @Test void elMontoYLosIdentificadoresSeGeneranEnServidorSinExponerClaves(){
        var s=iniciar();var i=memoria.buscar(s.intento()).orElseThrow();
        assertEquals(new BigDecimal("25.00"),i.monto());assertTrue(i.orden().length()<=15);assertTrue(i.transaccion().length()<=40);
        assertEquals("PENDIENTE",memoria.buscar(s.intento()).orElseThrow().estado());
        assertFalse(s.config().toString().contains(config.apiKey));assertFalse(s.config().toString().contains(config.hashKey));assertEquals(0,cobros);
    }
    @Test void rechazaMontoManipuladoYEstadoSinEntrega(){
        assertThrows(IllegalStateException.class,()->servicio.iniciar(10,new Inicio(BigDecimal.ONE)));
        pedido.getEstado().setNombre("EN_CAMINO");assertThrows(IllegalStateException.class,this::iniciar);assertTrue(memoria.datos.isEmpty());
    }
    @Test void otroInicioNoGeneraUnSegundoCobroNiToken(){iniciar();assertThrows(IllegalStateException.class,this::iniciar);assertEquals(1,tokens);}
    @Test void siNoSeObtieneTokenSePermiteReintentarSinMarcarPagado(){falloToken=true;assertThrows(IllegalStateException.class,this::iniciar);assertTrue(memoria.activo(10).isEmpty());assertEquals(0,cobros);falloToken=false;iniciar();}
    @Test void callbackEIpnRepetidosSonIdempotentes() throws Exception {
        var s=iniciar();var r=firmado(aprobacion(s));
        assertEquals("APROBADO",servicio.confirmar(10,r).estado());assertEquals(90,servicio.confirmar(null,r).pago().idpago());
        assertEquals(1,cobros);assertTrue(memoria.activo(10).isEmpty());
    }
    @Test void firmaFalsaYContenidoModificadoNoRegistranPago() throws Exception {
        var s=iniciar();var r=firmado(aprobacion(s));
        assertThrows(AccessDeniedException.class,()->servicio.confirmar(10,new Resultado(r.payloadHttp(),"AAAA",r.transactionId())));
        assertThrows(AccessDeniedException.class,()->servicio.confirmar(10,new Resultado(r.payloadHttp()+" ",r.signature(),r.transactionId())));
        assertEquals(0,cobros);
    }
    @Test void soloUsaDatosFirmadosYRechazaOtroPedido() throws Exception {
        var s=iniciar();var r=firmado(aprobacion(s));
        assertThrows(AccessDeniedException.class,()->servicio.confirmar(11,r));assertEquals(0,cobros);
        assertThrows(AccessDeniedException.class,()->servicio.confirmar(10,new Resultado(r.payloadHttp(),r.signature(),"otra-transaccion")));
    }
    @Test void inclusoConFirmaValidaRechazaMontoMonedaComercioYOrdenAjena() throws Exception {
        var s=iniciar();String orden=memoria.buscar(s.intento()).orElseThrow().orden();
        for(var d:List.of(datos(s,"1.00","PEN",config.comercio,orden,"00"),datos(s,"25.00","USD",config.comercio,orden,"00"),
                datos(s,"25.00","PEN","9999999",orden,"00"),datos(s,"25.00","PEN",config.comercio,"OTRAORDEN","00"))) {
            var respuesta=firmado(d);assertThrows(AccessDeniedException.class,()->servicio.confirmar(10,respuesta));
        }
        assertEquals(0,cobros);assertTrue(memoria.activo(10).isPresent());
    }
    @Test void rechazoFirmadoPermiteNuevoIntentoYCancelacionSinFirmaNoLibera() throws Exception {
        var s=iniciar();var datos=new HashMap<>(aprobacion(s));datos.put("code","05");
        assertEquals("RECHAZADO",servicio.confirmar(10,firmado(datos)).estado());assertEquals(0,cobros);iniciar();
        assertThrows(AccessDeniedException.class,()->servicio.confirmar(10,new Resultado(null,null,null)));assertTrue(memoria.activo(10).isPresent());
    }
    @Test void recuperaAprobacionDesdeApiYNoRepiteRegistro() {
        var s=iniciar();consulta=json.valueToTree(aprobacion(s));
        assertEquals("APROBADO",servicio.verificar(10).estado());assertEquals("APROBADO",servicio.verificar(10).estado());assertEquals(1,cobros);
    }
    @Test void totalModificadoDurantePagoImpideRegistroAutomatico() throws Exception {
        var s=iniciar();pedido.getDetalles().getFirst().setCantidad(3);var r=firmado(aprobacion(s));
        assertThrows(IllegalStateException.class,()->servicio.confirmar(10,r));assertEquals(0,cobros);
    }
    @Test void clavesAusentesNoProducenUnaAprobacionSimulada(){
        var vacia=new IzipayConfig(true,true,"","","","","");assertFalse(vacia.disponible());assertThrows(RuntimeException.class,vacia::comprobar);
        assertFalse(new IzipayConfig(true,false,"1234567",config.apiKey,config.hashKey,config.rsa,"").disponible());
    }
    @Test void demoConsultaApiSinConfiarEnElCallbackYNoAdmiteIpn() {
        config=new IzipayConfig(true,true,"","","","","",true);preparar();
        var sesion=iniciar();consulta=json.valueToTree(aprobacion(sesion));
        assertThrows(AccessDeniedException.class,()->servicio.confirmar(null,new Resultado(null,null,null)));
        assertEquals(0,cobros);
        assertEquals("APROBADO",servicio.confirmar(10,new Resultado("contenido falso","firma falsa","otra transaccion")).estado());
        assertEquals(1,cobros);
        assertEquals("APROBADO",servicio.confirmar(10,new Resultado(null,null,null)).estado());
        assertEquals(1,cobros);
    }
    @Test void demoNoApruebaUnMontoAjenoAunqueElNavegadorDigaExito() {
        config=new IzipayConfig(true,true,"","","","","",true);preparar();
        var sesion=iniciar();String orden=memoria.buscar(sesion.intento()).orElseThrow().orden();
        consulta=json.valueToTree(datos(sesion,"1.00","PEN",config.comercio,orden,"00"));
        assertThrows(AccessDeniedException.class,()->servicio.confirmar(10,new Resultado("{\"code\":\"00\"}","",null)));
        assertEquals(0,cobros);assertTrue(memoria.activo(10).isPresent());
    }
    @Test void demoSoloSeHabilitaEnSandboxYNoAdmiteCambiarComercio() {
        var demo=new IzipayConfig(true,true,"9999999","otra clave","hash","rsa","https://otro.example",true);
        assertTrue(demo.disponible());assertEquals("4006089",demo.comercio);assertTrue(demo.ipn.isBlank());
        assertFalse(new IzipayConfig(true,false,"","","","","",true).disponible());
        assertFalse(new IzipayConfig(true,true,"1234567",config.apiKey,"",config.rsa,"").disponible());
    }

    @Test void demoProporcionaSoloFacturacionDePruebaYElComercioPropioReutilizaDatosGuardados() {
        var cliente=new ClienteModel();cliente.setDni("87654321");cliente.setTelefono("999999999");pedido.setCliente(cliente);
        var real=servicio.estado(10);assertFalse(real.demo());assertEquals("87654321",real.facturacion().get("document"));
        config=new IzipayConfig(true,true,"","","","","",true);preparar();pedido.setCliente(cliente);
        assertTrue(servicio.estado(10).demo());assertTrue(servicio.estado(10).facturacion().isEmpty());
        var sesion=iniciar();assertEquals("12345678",((Map<?,?>)sesion.config().get("billing")).get("document"));
        assertFalse(sesion.config().toString().contains("87654321"));
    }

    @Test void consultaExpiradaLiberaElIntentoSinCobrarNiMarcarPagado() {
        var sesion=iniciar();var datos=new HashMap<>(aprobacion(sesion));
        var orden=new HashMap<String,Object>(Map.of("orderNumber",memoria.buscar(sesion.intento()).orElseThrow().orden(),
                "currency","PEN","amount","25.00","uniqueId","","codeAuth","","stateMessage","Expirado"));
        datos.put("response",Map.of("merchant",Map.of("merchantCode",config.comercio),"order",List.of(orden)));
        consulta=json.valueToTree(datos);
        assertEquals("RECHAZADO",servicio.verificar(10).estado());assertEquals(0,cobros);
        assertEquals("ENTREGADO",pedido.getEstado().getNombre());assertTrue(memoria.activo(10).isEmpty());iniciar();
    }

    private void respuestaSinOperacion(Sesion s,String orden,String auth) {
        consulta=json.valueToTree(Map.of("code","MC","response",Map.of("merchant",Map.of("merchantCode",config.comercio),
            "order",List.of(Map.of("orderNumber",orden,"codeAuth",auth,"uniqueId","","stateMessage","Denegado")))));
    }
    @Test void demoSinOperacionPermiteReintentarSinRegistrarPago() {
        config=new IzipayConfig(true,true,"","","","","",true);preparar();var s=iniciar();
        respuestaSinOperacion(s,memoria.buscar(s.intento()).orElseThrow().orden(),"");
        assertEquals("RECHAZADO",servicio.verificar(10).estado());assertEquals(0,cobros);
        assertEquals("ENTREGADO",pedido.getEstado().getNombre());assertTrue(memoria.activo(10).isEmpty());iniciar();
    }
    @Test void comercioPropioNoLiberaUnaOperacionNoEncontrada() {
        var s=iniciar();respuestaSinOperacion(s,memoria.buscar(s.intento()).orElseThrow().orden(),"");
        assertEquals("PENDIENTE",servicio.verificar(10).estado());assertEquals(0,cobros);
        assertTrue(memoria.activo(10).isPresent());
    }
    @Test void demoNoLiberaOrdenAjenaNiRespuestaConAutorizacion() {
        config=new IzipayConfig(true,true,"","","","","",true);preparar();var s=iniciar();
        respuestaSinOperacion(s,"OTRAORDEN","");assertThrows(AccessDeniedException.class,()->servicio.verificar(10));
        respuestaSinOperacion(s,memoria.buscar(s.intento()).orElseThrow().orden(),"123456");
        assertThrows(AccessDeniedException.class,()->servicio.verificar(10));
        assertTrue(memoria.activo(10).isPresent());assertEquals(0,cobros);
    }

    private void caja() {
        var p=new pe.edu.restaurante.backend_restaurante.security.UsuarioPrincipal(77,"Caja","caja","",List.of("ADMINISTRADOR"),List.of());
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
            org.springframework.security.authentication.UsernamePasswordAuthenticationToken.authenticated(p,null,p.getAuthorities()));
    }
    @org.junit.jupiter.api.AfterEach void limpiarSesion(){org.springframework.security.core.context.SecurityContextHolder.clearContext();}
    @Test void mixtoCobraSoloSaldoYConfirmaTotalUnaSolaVezConDesglose() throws Exception {
        caja();var sesion=servicio.iniciar(10,new Inicio(new BigDecimal("25.00"),new BigDecimal("10.00"),new BigDecimal("20.00"),true));
        var intento=memoria.buscar(sesion.intento()).orElseThrow();assertEquals(new BigDecimal("15.00"),intento.monto());
        assertEquals("15.00",((Map<?,?>)sesion.config().get("order")).get("amount"));
        assertEquals("ENTREGADO",pedido.getEstado().getNombre());assertEquals(0,cobros);
        var respuesta=firmado(datos(sesion,"15.00","PEN",config.comercio,intento.orden(),"00"));
        var confirmado=servicio.confirmar(10,respuesta).pago();assertEquals(RegistroPagoCobranza.Metodo.MIXTO,confirmado.metodo());
        assertEquals(new BigDecimal("25.00"),confirmado.monto());assertEquals(new BigDecimal("10.00"),confirmado.vuelto());
        assertEquals(new BigDecimal("10.00"),confirmado.efectivo());assertEquals(new BigDecimal("15.00"),confirmado.izipay());
        servicio.confirmar(10,respuesta);assertEquals(1,cobros);
    }
    @Test void mixtoRechazaImportesInvalidosYAccesoPublico() {
        var diez=new BigDecimal("10.00");var total=new BigDecimal("25.00");
        assertThrows(AccessDeniedException.class,()->servicio.iniciar(10,new Inicio(total,diez,diez,true)));caja();
        for(var inicio:List.of(new Inicio(total,total,total,true),new Inicio(total,BigDecimal.ONE.negate(),diez,true),
            new Inicio(total,diez,BigDecimal.ONE,true),new Inicio(total,diez,diez,false),new Inicio(total,new BigDecimal("1.001"),diez,true)))
            assertThrows(IllegalArgumentException.class,()->servicio.iniciar(10,inicio));
        assertTrue(memoria.datos.isEmpty());
    }
    @Test void mixtoRechazadoConservaDesgloseSinCobrarYRechazaCobroDeTotalEnPasarela() throws Exception {
        caja();var s=servicio.iniciar(10,new Inicio(new BigDecimal("25.00"),new BigDecimal("10.00"),new BigDecimal("10.00"),true));
        var i=memoria.buscar(s.intento()).orElseThrow();
        var falso=firmado(datos(s,"25.00","PEN",config.comercio,i.orden(),"00"));
        assertThrows(AccessDeniedException.class,()->servicio.confirmar(10,falso));assertEquals(0,cobros);
        var rechazo=firmado(datos(s,"15.00","PEN",config.comercio,i.orden(),"05"));
        var estado=servicio.confirmar(10,rechazo);assertEquals("RECHAZADO",estado.estado());
        assertEquals(new BigDecimal("10.00"),estado.efectivo());assertEquals(0,cobros);
    }

}
