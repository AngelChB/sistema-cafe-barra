package pe.edu.restaurante.backend_restaurante.services;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.NoSuchElementException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import pe.edu.restaurante.backend_restaurante.dto.CajaDatos.*;
import pe.edu.restaurante.backend_restaurante.models.PagoModel;
import pe.edu.restaurante.backend_restaurante.repositories.CajaRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IzipayIntentoRepository;
import pe.edu.restaurante.backend_restaurante.security.UsuarioPrincipal;
import org.springframework.security.access.AccessDeniedException;

@Service
@Transactional(isolation=Isolation.READ_COMMITTED)
public class CajaService {
    private final CajaRepository repo;
    private final IzipayIntentoRepository intentos;
    public CajaService(CajaRepository repo,IzipayIntentoRepository intentos){this.repo=repo;this.intentos=intentos;}
    public void bloquear(){repo.bloquear();}
    public Turno exigirAbierta(){repo.bloquear();return repo.activa().orElseThrow(()->new IllegalStateException("Abre un turno en Caja y turnos antes de cobrar."));}
    private int usuario(){var p=UsuarioPrincipal.actual();if(p==null)throw new AccessDeniedException("Inicia sesión en Caja.");return p.getIdusuario();}
    public static BigDecimal dinero(BigDecimal valor,boolean cero){
        if(valor==null || valor.signum()<0 || (!cero && valor.signum()==0) || valor.compareTo(new BigDecimal("99999999.99"))>0 || valor.stripTrailingZeros().scale()>2)
            throw new IllegalArgumentException("Ingresa un importe válido de hasta dos decimales.");
        return valor.setScale(2,RoundingMode.UNNECESSARY);
    }
    private String texto(String valor,int max,boolean requerido){
        String t=valor==null?"":valor.strip();if(t.length()>max || requerido&&t.isBlank())throw new IllegalArgumentException("Completa el nombre o motivo con una longitud válida.");return t;
    }
    public Estado estado(){
        repo.bloquear();var actual=repo.activa().map(this::conTotales).orElse(null);
        return new Estado(actual,repo.historial(),actual==null?List.of():repo.movimientos(actual.id()),actual==null?List.of():repo.pendientes(actual.id()));
    }
    private Turno conTotales(Turno t){
        var totales=repo.totales(t.id());return new Turno(t.id(),t.nombre(),t.estado(),t.apertura(),t.cierre(),t.fondo(),t.abiertoPor(),t.cerradoPor(),t.contado(),
            totales.esperado(t.fondo()),t.diferencia(),t.nota(),totales);
    }
    public Estado abrir(Apertura datos){
        int usuario=usuario();if(datos==null)throw new IllegalArgumentException("Indica el fondo inicial y el nombre del turno.");
        String nombre=texto(datos.nombre(),80,true);BigDecimal fondo=dinero(datos.fondo(),true);
        repo.bloquear();if(repo.activa().isPresent())throw new IllegalStateException("Ya hay un turno abierto. Ciérralo antes de abrir otro.");
        repo.abrir(nombre,fondo,usuario);return estado();
    }
    public Estado movimiento(NuevoMovimiento datos){
        if(datos==null || !List.of("INGRESO","RETIRO").contains(datos.tipo()))throw new IllegalArgumentException("El movimiento debe ser INGRESO o RETIRO.");
        int usuario=usuario();BigDecimal monto=dinero(datos.monto(),false);String motivo=texto(datos.motivo(),200,true);
        var turno=exigirAbierta();if(turno.id()!=datos.turno())throw new IllegalStateException("El turno cambió. Actualiza la caja.");
        if("RETIRO".equals(datos.tipo()) && repo.totales(turno.id()).esperado(turno.fondo()).compareTo(monto)<0)
            throw new IllegalArgumentException("El retiro supera el efectivo esperado de la caja.");
        repo.movimiento(turno.id(),datos.tipo(),monto,motivo,usuario);return estado();
    }
    public Turno cerrar(Cierre datos){
        int usuario=usuario();if(datos==null)throw new IllegalArgumentException("Indica el efectivo contado.");
        BigDecimal contado=dinero(datos.contado(),true);String nota=texto(datos.nota(),500,false);repo.bloquear();
        var turno=repo.buscar(datos.turno()).orElseThrow(()->new NoSuchElementException("Turno no encontrado."));
        if("CERRADA".equals(turno.estado())) {
            if(turno.contado().compareTo(contado)!=0 || !java.util.Objects.equals(turno.nota(),nota))
                throw new IllegalStateException("El turno ya fue cerrado con otros datos. Consulta su resumen.");
            return turno;
        }
        if(repo.activa().map(Turno::id).orElse(-1L)!=turno.id())throw new IllegalStateException("El turno cambió. Actualiza la caja.");
        if(!repo.pendientes(turno.id()).isEmpty())throw new IllegalStateException("Hay intentos Izipay pendientes. Comprueba sus resultados antes de cerrar.");
        var totales=repo.totales(turno.id());BigDecimal esperado=totales.esperado(turno.fondo());
        if(datos.esperado()==null || esperado.compareTo(datos.esperado())!=0)
            throw new IllegalStateException("El efectivo esperado cambió. Actualiza la caja y revisa el cierre otra vez.");
        if(contado.compareTo(esperado)!=0 && nota.isBlank())throw new IllegalArgumentException("Escribe una observación para explicar la diferencia de caja.");
        repo.cerrar(turno.id(),usuario,contado,esperado,nota,totales);return repo.buscar(turno.id()).orElseThrow();
    }
    public void reservarIntento(String intento){var turno=exigirAbierta();repo.vincularIntento(turno.id(),intento);}
    public void validarTurnoIntento(String intento){
        var turno=exigirAbierta();var original=repo.turnoIntento(intento);
        if(original.isPresent() && original.get()!=turno.id())throw new IllegalStateException("La operación pertenece a otro turno. Revisa el pago con Caja.");
    }
    public void registrar(PagoModel pago){
        var turno=exigirAbierta();BigDecimal efectivo=BigDecimal.ZERO,online=BigDecimal.ZERO;boolean prueba=false;
        String metodo=pago.getMetodoPago().toUpperCase(java.util.Locale.ROOT);
        if("EFECTIVO".equals(metodo))efectivo=pago.getMonto();
        else if("IZIPAY".equals(metodo)||"MIXTO".equals(metodo)) {
            var intento=intentos.activo(pago.getIdpedido()).orElseThrow(()->new IllegalStateException("Falta el intento verificado del pago."));
            validarTurnoIntento(intento.id());
            efectivo=intento.efectivo();online=intento.monto();prueba=intento.sandbox();
            if(efectivo.add(online).compareTo(pago.getMonto())!=0)throw new IllegalStateException("El desglose no coincide con el cobro.");
        } else online=pago.getMonto();
        repo.cobro(turno.id(),pago.getIdpago(),metodo,pago.getMonto(),efectivo,online,prueba);
    }
}
