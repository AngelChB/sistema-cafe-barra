package pe.edu.restaurante.backend_restaurante.repositories;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.restaurante.backend_restaurante.models.*;
import pe.edu.restaurante.backend_restaurante.dto.CajaDatos.*;
import tools.jackson.databind.json.JsonMapper;

@Repository
@Transactional
public class CajaRepository {
    private final ICajaTurnoRepository turnos;
    @Autowired private ICajaControlRepository control;
    @Autowired private ICajaCobroRepository cobros;
    @Autowired private ICajaIntentoRepository cajaIntentos;
    @Autowired private ICajaMovimientoRepository movimientos;
    @Autowired private IIzipayIntentoJpaRepository intentos;
    @PersistenceContext private EntityManager em;
    private final JsonMapper json=JsonMapper.builder().build();
    public CajaRepository(ICajaTurnoRepository turnos) { this.turnos=turnos; }
    public void bloquear() {
        control.bloquear().orElseThrow(()->new IllegalStateException("Falta inicializar el control de Caja."));
    }
    private Turno datos(CajaTurnoModel m) {
        return new Turno(m.getId(),m.getNombre(),m.getActivo()==null?"CERRADA":"ABIERTA",m.getApertura(),m.getCierre(),
            m.getFondo(),m.getAbiertoPor().getNombre(),m.getCerradoPor()==null?null:m.getCerradoPor().getNombre(),
            m.getContado(),m.getEsperado(),m.getDiferencia(),m.getNota(),
            m.getResumenJson()==null?null:json.readValue(m.getResumenJson(),Totales.class));
    }
    public Optional<Turno> activa() { return turnos.findByActivo(1).map(this::datos); }
    public Optional<Turno> buscar(long id) { return turnos.findById(id).map(this::datos); }
    public List<Turno> historial() { return turnos.findTop30ByActivoIsNullOrderByIdDesc().stream().map(this::datos).toList(); }
    public long abrir(String nombre,BigDecimal fondo,int usuario) {
        var m=new CajaTurnoModel();m.setActivo(1);m.setNombre(nombre);m.setApertura(LocalDateTime.now());m.setFondo(fondo);
        m.setAbiertoPor(em.getReference(UsuarioModel.class,usuario));return turnos.saveAndFlush(m).getId();
    }
    public void vincularIntento(long turno,String intento) {
        var m=new CajaIntentoModel();m.setIntentoIzipay(em.getReference(IzipayIntentoModel.class,intento));
        m.setTurno(em.getReference(CajaTurnoModel.class,turno));cajaIntentos.saveAndFlush(m);
    }
    public Optional<Long> turnoIntento(String id) { return cajaIntentos.findById(id).map(m->m.getTurno().getId()); }
    public List<Pendiente> pendientes(long turno) {
        return intentos.pendientes(turno).stream().map(m->new Pendiente(m.getPedido().getIdpedido(),m.getEstado(),m.getMonto(),m.getEfectivo())).toList();
    }
    public void cobro(long turno,int pago,String metodo,BigDecimal monto,BigDecimal efectivo,BigDecimal online,boolean prueba) {
        var m=new CajaCobroModel();m.setPago(em.getReference(PagoModel.class,pago));m.setTurno(em.getReference(CajaTurnoModel.class,turno));
        m.setFecha(LocalDateTime.now());m.setMetodo(metodo);m.setMonto(monto);m.setEfectivo(efectivo);m.setElectronico(online);m.setPrueba(prueba);
        cobros.saveAndFlush(m);
    }
    public Totales totales(long turno) {
        var ventas=cobros.findByTurno_Id(turno);
        BigDecimal total=BigDecimal.ZERO,efectivo=BigDecimal.ZERO,electronico=BigDecimal.ZERO,pruebas=BigDecimal.ZERO,efectivoPruebas=BigDecimal.ZERO;
        for(var m:ventas) {
            total=total.add(m.getMonto());efectivo=efectivo.add(m.getEfectivo());
            if(Boolean.TRUE.equals(m.getPrueba())) {pruebas=pruebas.add(m.getMonto());efectivoPruebas=efectivoPruebas.add(m.getEfectivo());}
            else electronico=electronico.add(m.getElectronico());
        }
        BigDecimal ingresos=BigDecimal.ZERO,retiros=BigDecimal.ZERO;
        for(var m:movimientos.findByTurno_IdOrderByIdDesc(turno)) {
            if("INGRESO".equals(m.getTipo()))ingresos=ingresos.add(m.getMonto());
            if("RETIRO".equals(m.getTipo()))retiros=retiros.add(m.getMonto());
        }
        return new Totales(ventas.size(),total,efectivo,electronico,pruebas,efectivoPruebas,ingresos,retiros);
    }
    public List<Movimiento> movimientos(long turno) {
        return movimientos.findByTurno_IdOrderByIdDesc(turno).stream().map(m->new Movimiento(m.getId(),m.getTipo(),m.getMonto(),m.getMotivo(),m.getUsuario().getNombre(),m.getFecha())).toList();
    }
    public void movimiento(long turno,String tipo,BigDecimal monto,String motivo,int usuario) {
        var m=new CajaMovimientoModel();m.setTurno(em.getReference(CajaTurnoModel.class,turno));m.setTipo(tipo);m.setMonto(monto);m.setMotivo(motivo);
        m.setUsuario(em.getReference(UsuarioModel.class,usuario));m.setFecha(LocalDateTime.now());movimientos.saveAndFlush(m);
    }
    public void cerrar(long turno,int usuario,BigDecimal contado,BigDecimal esperado,String nota,Totales totales) {
        var m=turnos.findById(turno).orElseThrow();
        if(m.getActivo()==null)throw new IllegalStateException("El turno ya está cerrado.");
        m.setActivo(null);m.setCierre(LocalDateTime.now());m.setCerradoPor(em.getReference(UsuarioModel.class,usuario));m.setContado(contado);
        m.setEsperado(esperado);m.setDiferencia(contado.subtract(esperado));m.setNota(nota);m.setResumenJson(json.writeValueAsString(totales));turnos.flush();
    }
}
