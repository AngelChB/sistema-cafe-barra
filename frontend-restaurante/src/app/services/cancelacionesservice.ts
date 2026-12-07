import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { switchMap } from 'rxjs';
import { appsettings } from '../configuracion/appsettings';

export interface Cancelacion {
  id:number;idpedido:number;cliente:string;mesa:number|null;estadoAnterior:string;
  estado:'SOLICITADA'|'CANCELADA'|'RECHAZADA';motivo:string;solicitadoPor:string;fecha:string;
  resueltoPor:string|null;resuelto:string|null;nota:string|null;
  productos:{iddetalle:number;producto:string;cantidad:number;precio:number;preparados:number|null}[];
  evidencia:boolean;
}
@Injectable({providedIn:'root'})
export class Cancelacionesservice {
  private http=inject(HttpClient);
  private base=appsettings.apiurl+'cancelaciones';
  listar(){return this.http.get<Cancelacion[]>(this.base);}
  evidencia(id:number){return this.http.get(`${this.base}/${id}/evidencia`,{responseType:'blob'});}
  resolver(id:number,aprobar:boolean,nota:string,preparados:{iddetalle:number;cantidad:number}[]){return this.put<Cancelacion>(`/${id}/resolver`,{aprobar,nota,preparados});}
  private put<T>(url:string,datos:unknown){return this.http.get(appsettings.apiurl+'auth/csrf',{responseType:'text'}).pipe(switchMap(()=>this.http.put<T>(this.base+url,datos)));}
}
