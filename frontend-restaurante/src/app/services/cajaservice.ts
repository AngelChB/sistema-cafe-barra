import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { switchMap } from 'rxjs';
import { appsettings } from '../configuracion/appsettings';

export interface TotalesCaja {operaciones:number;total:number;efectivo:number;electronico:number;pruebas:number;efectivoPruebas:number;ingresos:number;retiros:number;}
export interface TurnoCaja {id:number;nombre:string;estado:'ABIERTA'|'CERRADA';apertura:string;cierre:string|null;fondo:number;abiertoPor:string;cerradoPor:string|null;contado:number|null;esperado:number;diferencia:number|null;nota:string|null;totales:TotalesCaja;}
export interface EstadoCaja {turno:TurnoCaja|null;historial:TurnoCaja[];movimientos:{id:number;tipo:string;monto:number;motivo:string;usuario:string;fecha:string}[];pendientes:{idpedido:number;estado:string;monto:number;efectivo:number}[];}
export interface EstadisticasCaja {desde:string;hasta:string;incluyePruebas:boolean;operaciones:number;total:number;ticketPromedio:number;dias:{fecha:string;operaciones:number;total:number}[];medios:{nombre:string;operaciones:number;monto:number}[];productos:{nombre:string;cantidad:number;importe:number}[];}
@Injectable({providedIn:'root'})
export class Cajaservice {
  private readonly http=inject(HttpClient);
  private readonly base=appsettings.apiurl+'cobranza';
  estado(){return this.http.get<EstadoCaja>(this.base+'/caja');}
  abrir(nombre:string,fondo:number){return this.post<EstadoCaja>('/caja/abrir',{nombre,fondo});}
  movimiento(turno:number,tipo:string,monto:number,motivo:string){return this.post<EstadoCaja>('/caja/movimientos',{turno,tipo,monto,motivo});}
  cerrar(turno:number,contado:number,nota:string,esperado:number){return this.post<TurnoCaja>('/caja/cerrar',{turno,contado,nota,esperado});}
  estadisticas(desde:string,hasta:string,pruebas:boolean){return this.http.get<EstadisticasCaja>(this.base+'/estadisticas',{params:{desde,hasta,pruebas:String(pruebas)}});}
  private post<T>(ruta:string,body:unknown){return this.http.get(appsettings.apiurl+'auth/csrf',{responseType:'text'}).pipe(switchMap(()=>this.http.post<T>(this.base+ruta,body)));}
}
