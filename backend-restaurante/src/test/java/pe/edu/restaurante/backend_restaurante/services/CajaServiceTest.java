package pe.edu.restaurante.backend_restaurante.services;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import pe.edu.restaurante.backend_restaurante.dto.CajaDatos.*;
import pe.edu.restaurante.backend_restaurante.models.*;
import pe.edu.restaurante.backend_restaurante.repositories.*;
import pe.edu.restaurante.backend_restaurante.security.UsuarioPrincipal;

class CajaServiceTest {
    private static BigDecimal d(String s){return new BigDecimal(s);}
    private final BigDecimal cero=d("0.00");
    private Memoria repo;private CajaService caja;
    private class Memoria extends CajaRepository {
        final Map<Long,Turno> turnos=new LinkedHashMap<>();long secuencia;long cerrados;boolean pendiente;
        Totales total=new Totales(0,cero,cero,cero,cero,cero,cero,cero);
        final Map<String,Long> vinculados=new HashMap<>();
        Memoria(){super(null);}
        @Override public void bloquear(){}
        @Override public Optional<Turno> activa(){return turnos.values().stream().filter(t->"ABIERTA".equals(t.estado())).findFirst();}
        @Override public Optional<Turno> buscar(long id){return Optional.ofNullable(turnos.get(id));}
        @Override public List<Turno> historial(){return turnos.values().stream().filter(t->"CERRADA".equals(t.estado())).toList();}
        @Override public long abrir(String nombre,BigDecimal fondo,int u){long id=++secuencia;total=new Totales(0,cero,cero,cero,cero,cero,cero,cero);turnos.put(id,new Turno(id,nombre,"ABIERTA",LocalDateTime.now(),null,fondo,"Caja",null,null,null,null,null,null));return id;}
        @Override public Totales totales(long id){return total;}
        @Override public List<Movimiento> movimientos(long id){return List.of();}
        @Override public List<Pendiente> pendientes(long id){return pendiente?List.of(new Pendiente(8,"PENDIENTE",d("15.00"),d("10.00"))):List.of();}
        @Override public void vincularIntento(long turno,String intento){vinculados.put(intento,turno);}
        @Override public Optional<Long> turnoIntento(String i){return Optional.ofNullable(vinculados.get(i));}
        @Override public void movimiento(long turno,String tipo,BigDecimal monto,String motivo,int u){
            total=new Totales(total.operaciones(),total.total(),total.efectivo(),total.electronico(),total.pruebas(),total.efectivoPruebas(),total.ingresos().add("INGRESO".equals(tipo)?monto:cero),total.retiros().add("RETIRO".equals(tipo)?monto:cero));
        }
        @Override public void cobro(long turno,int pago,String metodo,BigDecimal monto,BigDecimal efectivo,BigDecimal online,boolean prueba){
            total=new Totales(total.operaciones()+1,total.total().add(monto),total.efectivo().add(efectivo),total.electronico().add(prueba?cero:online),total.pruebas().add(prueba?monto:cero),total.efectivoPruebas().add(prueba?efectivo:cero),total.ingresos(),total.retiros());
        }
        @Override public void cerrar(long id,int u,BigDecimal contado,BigDecimal esperado,String nota,Totales snapshot){
            cerrados++;var t=turnos.get(id);turnos.put(id,new Turno(id,t.nombre(),"CERRADA",t.apertura(),LocalDateTime.now(),t.fondo(),t.abiertoPor(),"Caja",contado,esperado,contado.subtract(esperado),nota,snapshot));
        }
    }
    @BeforeEach void preparar(){repo=new Memoria();caja=new CajaService(repo,new IzipayIntentoRepository(null,null));var p=new UsuarioPrincipal(1,"Caja","caja","",List.of("CAJERO"),List.of());SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(p,null,p.getAuthorities()));}
    @AfterEach void limpiar(){SecurityContextHolder.clearContext();}
    private Turno abrir(){return caja.abrir(new Apertura("Mañana",d("100.00"))).turno();}
    @Test void noPermiteCobrarSinAbrirNiAbrirDosTurnos(){assertThrows(IllegalStateException.class,()->caja.exigirAbierta());abrir();assertThrows(IllegalStateException.class,this::abrir);}
    @Test void validaFondosYAutenticacion(){for(var importe:List.of(d("-1"),d("0.001"),d("100000000")))assertThrows(IllegalArgumentException.class,()->caja.abrir(new Apertura("Caja",importe)));SecurityContextHolder.clearContext();assertThrows(org.springframework.security.access.AccessDeniedException.class,this::abrir);}
    @Test void ingresoRetiroArqueoYCierreConDiferenciaYReintento(){
        var t=abrir();caja.movimiento(new NuevoMovimiento(t.id(),"INGRESO",d("20.00"),"Cambio"));caja.movimiento(new NuevoMovimiento(t.id(),"RETIRO",d("7.00"),"Compra"));
        assertEquals(d("113.00"),caja.estado().turno().esperado());
        assertThrows(IllegalArgumentException.class,()->caja.cerrar(new Cierre(t.id(),d("112.00"),"",d("113.00"))));
        var cierre=caja.cerrar(new Cierre(t.id(),d("112.00"),"Falta un sol",d("113.00")));assertEquals(d("-1.00"),cierre.diferencia());
        caja.cerrar(new Cierre(t.id(),d("112.00"),"Falta un sol",d("113.00")));assertEquals(1,repo.cerrados);
        assertThrows(IllegalStateException.class,()->caja.cerrar(new Cierre(t.id(),d("115.00"),"Otro",d("113.00"))));
        var siguiente=abrir();assertNotEquals(t.id(),siguiente.id());assertEquals(d("113.00"),repo.buscar(t.id()).orElseThrow().esperado());
    }
    @Test void unCobroConcurrenteInvalidaLaRevisionDelCierre(){var t=abrir();repo.total=new Totales(1,d("25.00"),d("25.00"),cero,cero,cero,cero,cero);assertThrows(IllegalStateException.class,()->caja.cerrar(new Cierre(t.id(),d("100.00"),"",d("100.00"))));assertEquals(0,repo.cerrados);}
    @Test void noCierraConIzipayPendienteNiRetirosSinSaldo(){var t=abrir();repo.pendiente=true;assertThrows(IllegalStateException.class,()->caja.cerrar(new Cierre(t.id(),d("100.00"),"",d("100.00"))));assertThrows(IllegalArgumentException.class,()->caja.movimiento(new NuevoMovimiento(t.id(),"RETIRO",d("101.00"),"Compra")));assertEquals(0,repo.cerrados);}
    @Test void rechazaMovimientosDeOtroTurnoYFechasInvalidas(){abrir();assertThrows(IllegalStateException.class,()->caja.movimiento(new NuevoMovimiento(99,"INGRESO",d("1.00"),"Cambio")));assertThrows(IllegalArgumentException.class,()->EstadisticasService.validar(LocalDate.of(2026,1,2),LocalDate.of(2026,1,1)));assertThrows(IllegalArgumentException.class,()->EstadisticasService.validar(LocalDate.of(2026,1,1),LocalDate.of(2026,5,1)));EstadisticasService.validar(LocalDate.of(2026,1,1),LocalDate.of(2026,4,3));}
    @Test void elVueltoNoSeSumaComoVentaEnEfectivo(){abrir();var p=new PagoModel();p.setIdpago(1);p.setMonto(d("25.00"));p.setMetodoPago("EFECTIVO");caja.registrar(p);assertEquals(d("125.00"),caja.estado().turno().esperado());assertEquals(1,caja.estado().turno().totales().operaciones());}
    @Test void mixtoIncluyeEfectivoRecibidoAunqueIzipaySeaSandboxYNoCambiaTurno(){
        var t=abrir();var pedido=new PedidoModel();pedido.setIdpedido(8);var pago=new PagoModel();pago.setIdpago(1);pago.setPedido(pedido);pago.setMonto(d("25.00"));pago.setMetodoPago("MIXTO");
        var intento=new IzipayIntentoRepository.Intento("test",8,"tx","orden",d("15.00"),"PENDIENTE","4006089",true,1,null,null,LocalDateTime.now(),d("10.00"),d("20.00"));
        var intentos=new IzipayIntentoRepository(null,null){@Override public Optional<Intento> activo(int p){return Optional.of(intento);}};
        caja=new CajaService(repo,intentos);caja.reservarIntento("test");caja.registrar(pago);
        var actual=caja.estado().turno();assertEquals(d("110.00"),actual.esperado());assertEquals(d("25.00"),actual.totales().pruebas());assertEquals(d("10.00"),actual.totales().efectivoPruebas());
        repo.vinculados.put("test",t.id()+1);assertThrows(IllegalStateException.class,()->caja.registrar(pago));
    }
}
