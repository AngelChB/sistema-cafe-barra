package pe.edu.restaurante.backend_restaurante.services;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.restaurante.backend_restaurante.dto.CajaDatos.*;
import pe.edu.restaurante.backend_restaurante.models.*;
import pe.edu.restaurante.backend_restaurante.repositories.*;

@Service
public class EstadisticasService {
    @org.springframework.beans.factory.annotation.Autowired private CuentaMesaService cuentas;
    private final IPagoRepository pagos;
    private final ICajaCobroRepository cobros;
    private final IIzipayIntentoJpaRepository intentos;
    public EstadisticasService(IPagoRepository pagos,ICajaCobroRepository cobros,IIzipayIntentoJpaRepository intentos) {
        this.pagos=pagos;this.cobros=cobros;this.intentos=intentos;
    }
    public static void validar(LocalDate desde,LocalDate hasta) {
        if(desde==null||hasta==null||hasta.isBefore(desde)||ChronoUnit.DAYS.between(desde,hasta)>92)
            throw new IllegalArgumentException("Selecciona un intervalo de hasta 93 días, con inicio anterior o igual al fin.");
    }
    @Transactional(readOnly=true)
    public Estadisticas consultar(LocalDate desde,LocalDate hasta,boolean incluirPruebas) {
        validar(desde,hasta);
        var lista=pagos.aprobadosEntre(desde.atStartOfDay(),hasta.plusDays(1).atStartOfDay());
        var ids=lista.stream().map(PagoModel::getIdpago).toList();
        var porPago=new HashMap<Integer,CajaCobroModel>();cobros.findAllById(ids).forEach(c->porPago.put(c.getIdpago(),c));
        var detallesIzipay=new HashMap<Integer,IzipayIntentoModel>();
        if(!ids.isEmpty())intentos.findByPago_IdpagoIn(ids).forEach(i->detallesIzipay.put(i.getPago().getIdpago(),i));
        var dias=new TreeMap<LocalDate,Dia>();
        var productos=new HashMap<Integer,Producto>();
        BigDecimal total=BigDecimal.ZERO,cash=BigDecimal.ZERO,online=BigDecimal.ZERO,otros=BigDecimal.ZERO;
        long operaciones=0,nCash=0,nOnline=0,nOtros=0;
        for(var pago:lista) {
            var cobro=porPago.get(pago.getIdpago());var intento=detallesIzipay.get(pago.getIdpago());
            boolean prueba=cobro!=null?Boolean.TRUE.equals(cobro.getPrueba()):intento!=null&&Boolean.TRUE.equals(intento.getSandbox());
            if(prueba&&!incluirPruebas)continue;
            String metodo=pago.getMetodoPago().toUpperCase(Locale.ROOT);BigDecimal efectivo;
            if(cobro!=null)efectivo=cobro.getEfectivo();
            else if("EFECTIVO".equals(metodo))efectivo=pago.getMonto();
            else if("MIXTO".equals(metodo)&&intento!=null)efectivo=intento.getEfectivo();
            else efectivo=BigDecimal.ZERO;
            if("MIXTO".equals(metodo)&&cobro==null&&intento==null)throw new IllegalStateException("Falta el desglose de un pago mixto.");
            var fecha=(cobro==null?pago.getFecha():cobro.getFecha()).toLocalDate();
            var anterior=dias.getOrDefault(fecha,new Dia(fecha.toString(),0,BigDecimal.ZERO));
            dias.put(fecha,new Dia(fecha.toString(),anterior.operaciones()+1,anterior.total().add(pago.getMonto())));
            total=total.add(pago.getMonto());operaciones++;cash=cash.add(efectivo);if(efectivo.signum()>0)nCash++;
            if(Set.of("IZIPAY","MIXTO").contains(metodo)){online=online.add(pago.getMonto().subtract(efectivo));nOnline++;}
            else if(!"EFECTIVO".equals(metodo)){otros=otros.add(pago.getMonto());nOtros++;}
            var lineas=cuentas==null ? pago.getPedido().getDetalles()
                    : cuentas.miembros(pago.getPedido()).stream().flatMap(p->p.getDetalles().stream()).toList();
            for(var linea:lineas) {
                var p=linea.getProducto();var ant=productos.getOrDefault(p.getIdproducto(),new Producto(p.getNombre(),0,BigDecimal.ZERO));
                productos.put(p.getIdproducto(),new Producto(p.getNombre(),ant.cantidad()+linea.getCantidad(),
                    ant.importe().add(linea.getPrecioUnitario().multiply(BigDecimal.valueOf(linea.getCantidad())))));
            }
        }
        var serie=new ArrayList<Dia>();
        for(var d=desde;!d.isAfter(hasta);d=d.plusDays(1))serie.add(dias.getOrDefault(d,new Dia(d.toString(),0,BigDecimal.ZERO)));
        var medios=List.of(new Medio("Efectivo",nCash,cash),new Medio("Izipay",nOnline,online),new Medio("Otros electrónicos",nOtros,otros));
        var masVendidos=productos.entrySet().stream().sorted(Comparator.<Map.Entry<Integer,Producto>>comparingLong(e->e.getValue().cantidad()).reversed()
            .thenComparing(e->e.getValue().nombre()).thenComparingInt(Map.Entry::getKey)).limit(10).map(Map.Entry::getValue).toList();
        return new Estadisticas(desde.toString(),hasta.toString(),incluirPruebas,operaciones,total,
            operaciones==0?BigDecimal.ZERO:total.divide(BigDecimal.valueOf(operaciones),2,RoundingMode.HALF_UP),serie,medios,masVendidos);
    }
}
