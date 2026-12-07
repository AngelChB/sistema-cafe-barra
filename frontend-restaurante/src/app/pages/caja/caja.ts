import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { finalize } from 'rxjs';
import { Cajaservice, EstadoCaja, TurnoCaja } from '../../services/cajaservice';
import { Izipayservice } from '../../services/izipayservice';

@Component({selector:'app-caja',imports:[CurrencyPipe,DatePipe,FormsModule],templateUrl:'./caja.html',styleUrl:'./caja.css'})
export class Caja {
  private readonly servicio=inject(Cajaservice);private readonly izipay=inject(Izipayservice);private readonly destroy=inject(DestroyRef);
  readonly estado=signal<EstadoCaja|null>(null);readonly trabajando=signal(false);readonly error=signal('');readonly aviso=signal('');
  readonly reporte=signal<TurnoCaja|null>(null);readonly revision=signal(false);
  nombre='';fondo='0';tipo='RETIRO';monto='';motivo='';nota='';readonly contado=signal('');
  readonly diferencia=computed(()=>{const monto=this.importe(this.contado()),turno=this.estado()?.turno;return monto==null||!turno?null:Math.round((monto-turno.esperado)*100)/100;});
  constructor(){this.cargar();}
  importe(texto:string):number|null {if(!/^[0-9]+(?:[.,][0-9]{1,2})?$/.test(texto.trim()))return null;const valor=Number(texto.replace(',','.'));return Number.isFinite(valor)&&valor<=99999999.99?valor:null;}
  private mensaje(e:any){return e.error?.mensaje ?? e.error?.detail ?? 'No se pudo completar la operación. Actualiza la caja antes de reintentar.';}
  cargar(){
    if(this.trabajando())return;this.trabajando.set(true);this.error.set('');
    this.servicio.estado().pipe(takeUntilDestroyed(this.destroy),finalize(()=>this.trabajando.set(false))).subscribe({next:e=>{this.estado.set(e);this.revision.set(false);},error:e=>this.error.set(this.mensaje(e))});
  }
  abrir(){
    if(this.trabajando())return;const fondo=this.importe(this.fondo);
    if(fondo==null||!this.nombre.trim()){this.error.set('Indica el nombre del turno y un fondo inicial válido.');return;}
    this.trabajando.set(true);this.error.set('');this.aviso.set('');
    this.servicio.abrir(this.nombre.trim(),fondo).pipe(takeUntilDestroyed(this.destroy),finalize(()=>this.trabajando.set(false))).subscribe({next:e=>{this.estado.set(e);this.nombre='';this.contado.set('');this.nota='';this.aviso.set('Turno abierto. Ya puedes registrar cobros.');},error:e=>this.error.set(this.mensaje(e))});
  }
  registrarMovimiento(){
    const turno=this.estado()?.turno,monto=this.importe(this.monto);if(this.trabajando()||!turno)return;
    if(monto==null||monto<=0||!this.motivo.trim()){this.error.set('Indica un importe mayor que cero y el motivo.');return;}
    this.trabajando.set(true);this.error.set('');this.aviso.set('');
    this.servicio.movimiento(turno.id,this.tipo,monto,this.motivo.trim()).pipe(takeUntilDestroyed(this.destroy),finalize(()=>this.trabajando.set(false))).subscribe({next:e=>{this.estado.set(e);this.monto='';this.motivo='';this.revision.set(false);this.aviso.set('Movimiento registrado.');},error:e=>this.error.set(this.mensaje(e))});
  }
  revisarCierre(){
    if(this.trabajando())return;
    if(this.diferencia()==null){this.error.set('Ingresa el efectivo contado.');return;}
    if(this.estado()?.pendientes.length){this.error.set('Comprueba los intentos pendientes de Izipay antes de cerrar.');return;}
    if(this.diferencia()!==0&&!this.nota.trim()){this.error.set('Explica la diferencia en las observaciones.');return;}
    this.error.set('');this.revision.set(true);
  }
  cerrar(){
    const turno=this.estado()?.turno,contado=this.importe(this.contado());if(this.trabajando()||!turno||contado==null||!this.revision())return;
    this.trabajando.set(true);this.error.set('');this.aviso.set('');
    this.servicio.cerrar(turno.id,contado,this.nota.trim(),turno.esperado).pipe(takeUntilDestroyed(this.destroy),finalize(()=>this.trabajando.set(false))).subscribe({next:t=>{this.reporte.set(t);this.estado.update(e=>e?{...e,turno:null,movimientos:[],pendientes:[],historial:[t,...e.historial.filter(x=>x.id!==t.id)].slice(0,30)}:e);this.revision.set(false);this.contado.set('');this.nota='';this.aviso.set('Turno cerrado. El resumen quedó guardado.');},error:e=>{this.revision.set(false);this.error.set(this.mensaje(e));}});
  }
  comprobar(pedido:number){
    if(this.trabajando())return;this.trabajando.set(true);this.error.set('');
    this.izipay.verificar(this.izipay.url(pedido)).pipe(takeUntilDestroyed(this.destroy),finalize(()=>this.trabajando.set(false))).subscribe({next:()=>{this.trabajando.set(false);this.cargar();},error:e=>this.error.set(this.mensaje(e))});
  }
}
