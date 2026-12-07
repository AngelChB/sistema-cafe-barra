import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { Caja } from './caja';
import { Cajaservice, EstadoCaja, TurnoCaja } from '../../services/cajaservice';
import { Izipayservice } from '../../services/izipayservice';

const totales={operaciones:0,total:0,efectivo:0,electronico:0,pruebas:0,efectivoPruebas:0,ingresos:0,retiros:0};
const turno:TurnoCaja={id:1,nombre:'Mañana',estado:'ABIERTA',apertura:'2026-11-27T08:00:00',cierre:null,fondo:100,abiertoPor:'Caja',cerradoPor:null,contado:null,esperado:100,diferencia:null,nota:null,totales};
const estado:EstadoCaja={turno,historial:[],movimientos:[],pendientes:[]};
describe('Caja por turnos',()=>{
  const servicio={estado:vi.fn(),abrir:vi.fn(),cerrar:vi.fn(),movimiento:vi.fn()};
  beforeEach(()=>{vi.clearAllMocks();servicio.estado.mockReturnValue(of(estado));TestBed.configureTestingModule({imports:[Caja],providers:[{provide:Cajaservice,useValue:servicio},{provide:Izipayservice,useValue:{}}]});});
  it('abre turno con fondo validado y no envía importes inválidos',()=>{
    servicio.estado.mockReturnValue(of({...estado,turno:null}));servicio.abrir.mockReturnValue(of(estado));
    const fixture=TestBed.createComponent(Caja),c=fixture.componentInstance;c.nombre='Tarde';c.fondo='-1';c.abrir();expect(servicio.abrir).not.toHaveBeenCalled();
    c.fondo='50,00';c.abrir();expect(servicio.abrir).toHaveBeenCalledExactlyOnceWith('Tarde',50);expect(c.estado()?.turno?.id).toBe(1);
  });
  it('exige revisar cierre y envía el importe esperado para detectar cambios concurrentes',()=>{
    const cierre={...turno,estado:'CERRADA' as const,cierre:'2026-11-27T12:00:00',contado:100,diferencia:0,cerradoPor:'Caja'};
    servicio.cerrar.mockReturnValue(of(cierre));const fixture=TestBed.createComponent(Caja),c=fixture.componentInstance;
    c.contado.set('100');c.cerrar();expect(servicio.cerrar).not.toHaveBeenCalled();c.revisarCierre();expect(c.revision()).toBe(true);c.cerrar();
    expect(servicio.cerrar).toHaveBeenCalledExactlyOnceWith(1,100,'',100);expect(c.estado()?.turno).toBeNull();expect(c.reporte()?.estado).toBe('CERRADA');
  });
  it('bloquea revisión con Izipay pendiente o con diferencia sin observación',()=>{
    const fixture=TestBed.createComponent(Caja),c=fixture.componentInstance;c.contado.set('99');c.revisarCierre();expect(c.revision()).toBe(false);
    c.nota='Falta un sol';c.estado.set({...estado,pendientes:[{idpedido:8,estado:'PENDIENTE',monto:15,efectivo:10}]});c.revisarCierre();expect(c.revision()).toBe(false);expect(servicio.cerrar).not.toHaveBeenCalled();
  });
  it('muestra el total y el desglose sin etiquetas técnicas en caja',()=>{
    servicio.estado.mockReturnValue(of({...estado,turno:{...turno,esperado:110,totales:{...totales,total:22,efectivo:10,pruebas:22,efectivoPruebas:10}}}));
    const fixture=TestBed.createComponent(Caja);fixture.detectChanges();expect(fixture.nativeElement.textContent).toContain('Total cobrado del turno');expect(fixture.nativeElement.textContent).toContain('22.00');expect(fixture.nativeElement.textContent).toContain('12.00');expect(fixture.nativeElement.textContent).not.toContain('sandbox');expect(fixture.nativeElement.textContent).not.toContain('simulado');
  });
  it('el cierre registrado presenta efectivo y electrónicos como partes del mismo total',()=>{
    const fixture=TestBed.createComponent(Caja);fixture.componentInstance.reporte.set({...turno,estado:'CERRADA',contado:37,esperado:37,diferencia:0,totales:{...totales,total:49,efectivo:37,pruebas:22,efectivoPruebas:10}});fixture.detectChanges();
    const reporte=fixture.nativeElement.querySelector('.reporte');expect(reporte.textContent).toContain('49.00');expect(reporte.textContent).toContain('37.00');expect(reporte.textContent).toContain('12.00');expect(reporte.textContent).toContain('Pagos electrónicos');expect(reporte.textContent).not.toContain('pruebas');
  });

});
