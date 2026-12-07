import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { of, Subject } from 'rxjs';
import { Cancelaciones } from './cancelaciones';
import { Cancelacion, Cancelacionesservice } from '../../services/cancelacionesservice';
import { Autenticacionservice } from '../../services/autenticacionservice';

const registro:Cancelacion={id:1,idpedido:10,cliente:'Cliente',mesa:2,estadoAnterior:'EN_PREPARACION',estado:'SOLICITADA',motivo:'Se retiró por demora',solicitadoPor:'Mesero',fecha:'2026-11-27T20:00:00',resueltoPor:null,resuelto:null,nota:null,productos:[{iddetalle:20,producto:'Plato',cantidad:2,precio:12,preparados:null}],evidencia:true};
describe('Cancelaciones',()=>{
  const admin=signal(true);
  const servicio={listar:vi.fn(),resolver:vi.fn(),evidencia:vi.fn()};
  beforeEach(()=>{vi.clearAllMocks();admin.set(true);servicio.listar.mockReturnValue(of([registro]));TestBed.configureTestingModule({imports:[Cancelaciones],providers:[{provide:Cancelacionesservice,useValue:servicio},{provide:Autenticacionservice,useValue:{esAdministrador:admin}}]});});
  it('requiere cantidades preparadas de todas las líneas y nota antes de autorizar',()=>{
    const f=TestBed.createComponent(Cancelaciones);f.detectChanges();const c=f.componentInstance;c.seleccionar(registro,'aprobar');c.nota.set('Revisado con Cocina');expect(c.valido()).toBe(false);c.cantidad(20,'3');expect(c.valido()).toBe(false);c.cantidad(20,'1');expect(c.valido()).toBe(true);
    const respuesta=new Subject<Cancelacion>();servicio.resolver.mockReturnValue(respuesta);c.guardar();c.guardar();expect(servicio.resolver).toHaveBeenCalledTimes(1);expect(servicio.resolver).toHaveBeenCalledWith(1,true,'Revisado con Cocina',[{iddetalle:20,cantidad:1}]);respuesta.next({...registro,estado:'CANCELADA'});respuesta.complete();expect(c.seleccionado()).toBeNull();
  });
  it('mesero puede consultar evidencia pero no autorizar',()=>{
    admin.set(false);const f=TestBed.createComponent(Cancelaciones);f.detectChanges();expect(f.nativeElement.textContent).toContain('Ver foto adjunta');expect(f.nativeElement.textContent).not.toContain('Autorizar cancelación');const c=f.componentInstance;c.seleccionar(registro,'rechazar');c.nota.set('Nota');c.guardar();expect(servicio.resolver).not.toHaveBeenCalled();
  });
  it('presenta solo cancelaciones, sin acciones de devolución',()=>{
    const f=TestBed.createComponent(Cancelaciones);f.detectChanges();
    expect(servicio.listar).toHaveBeenCalledWith();
    expect(f.nativeElement.textContent).toContain('Cancelaciones');
    expect(f.nativeElement.textContent).not.toContain('Registrar devolución');
  });
});
