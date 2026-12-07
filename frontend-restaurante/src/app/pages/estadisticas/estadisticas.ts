import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { finalize } from 'rxjs';
import { Cajaservice, EstadisticasCaja } from '../../services/cajaservice';

@Component({selector:'app-estadisticas',imports:[FormsModule,CurrencyPipe,DatePipe],templateUrl:'./estadisticas.html',styleUrl:'./estadisticas.css'})
export class Estadisticas {
  private readonly servicio=inject(Cajaservice);private readonly destroy=inject(DestroyRef);
  readonly datos=signal<EstadisticasCaja|null>(null);readonly cargando=signal(false);readonly error=signal('');
  desde='';hasta='';pruebas=true;
  readonly maximo=computed(()=>Math.max(1,...(this.datos()?.dias.map(d=>d.total)??[])));
  readonly maxProducto=computed(()=>Math.max(1,...(this.datos()?.productos.map(d=>d.cantidad)??[])));
  constructor(){this.periodo(7);}
  private hoy(){
    const partes=new Intl.DateTimeFormat('en-CA',{timeZone:'America/Lima',year:'numeric',month:'2-digit',day:'2-digit'}).formatToParts(new Date());
    const valor=(tipo:string)=>partes.find(p=>p.type===tipo)!.value;return `${valor('year')}-${valor('month')}-${valor('day')}`;
  }
  periodo(dias:number){if(this.cargando())return;this.hasta=this.hoy();const inicio=new Date(this.hasta+'T12:00:00Z');inicio.setUTCDate(inicio.getUTCDate()-dias+1);this.desde=inicio.toISOString().slice(0,10);this.consultar();}
  consultar(){
    if(this.cargando())return;
    if(!this.desde||!this.hasta||this.desde>this.hasta){this.error.set('Selecciona un intervalo de fechas válido.');return;}
    this.cargando.set(true);this.error.set('');
    this.servicio.estadisticas(this.desde,this.hasta,this.pruebas).pipe(takeUntilDestroyed(this.destroy),finalize(()=>this.cargando.set(false))).subscribe({next:d=>this.datos.set(d),error:e=>{this.datos.set(null);this.error.set(e.error?.mensaje ?? 'No se pudieron cargar las estadísticas. Vuelve a consultar.');}});
  }
  readonly anchoGrafico=computed(()=>Math.max(760,(this.datos()?.dias.length??1)*28+124));
  x(i:number){return 100+(i+0.5)*(this.anchoGrafico()-124)/Math.max(1,this.datos()?.dias.length??1);}
  anchoBarra(){return Math.min(48,(this.anchoGrafico()-124)/Math.max(1,this.datos()?.dias.length??1)*0.65);}
  y(total:number){return 222-total/this.maximo()*184;}
  etiqueta(i:number){const cantidad=this.datos()?.dias.length??1;return i===0||i===cantidad-1||i%Math.max(1,Math.ceil(cantidad/7))===0;}
  porcentaje(monto:number){return Math.round(monto/Math.max(1,this.datos()?.total??0)*1000)/10;}
}
