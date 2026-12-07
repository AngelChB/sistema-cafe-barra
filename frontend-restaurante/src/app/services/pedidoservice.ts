import { switchMap } from 'rxjs';
import { Cancelacion } from './cancelacionesservice';
import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { appsettings } from '../configuracion/appsettings';
import { EstadoPedido } from '../models/EstadoPedido';
import { MovimientoPedido, NuevoPedido, Pedido } from '../models/Pedido';

@Injectable({
  providedIn: 'root',
})
export class Pedidoservice {
  private http = inject(HttpClient);
  private miurl = appsettings.apiurl + 'pedidos';
  private miurlEstados = appsettings.apiurl + 'estados-pedido';

  listarpedidos() {
    return this.http.get<Pedido[]>(this.miurl);
  }

  listarSolicitudesQr() {
    return this.http.get<Pedido[]>(this.miurl + '/por-confirmar');
  }

  confirmarSolicitudQr(idpedido: number) {
    return this.http.put<void>(`${this.miurl}/${idpedido}/confirmar-qr`, {});
  }

  consultarPedido(idpedido: number) {
    return this.http.get<Pedido>(`${this.miurl}/${idpedido}`);
  }

  consultarHistorial(idpedido: number) {
    return this.http.get<MovimientoPedido[]>(`${appsettings.apiurl}historial-pedidos/pedido/${idpedido}`);
  }

  crearpedido(pedido: NuevoPedido) {
    return this.http.post<Pedido>(this.miurl, pedido);
  }

  cancelarpedido(idpedido: number, motivo: string, foto: File | null = null) {
    const datos = new FormData(); datos.append('motivo', motivo); if (foto) datos.append('foto', foto);
    return this.http.get(appsettings.apiurl+'auth/csrf', {responseType:'text'}).pipe(
      switchMap(() => this.http.put<Cancelacion>(`${this.miurl}/${idpedido}/cancelar`, datos)));
  }

  pausados() { return this.http.get<number[]>(appsettings.apiurl+'cancelaciones/pausados'); }

  confirmarEntrega(idpedido: number) {
    return this.http.put<Pedido>(`${this.miurl}/${idpedido}/entregar`, {});
  }

  listarestados() {
    return this.http.get<EstadoPedido[]>(this.miurlEstados);
  }

  actualizarestado(idpedido: number, idestado: number) {
    return this.http.put<Pedido>(`${this.miurl}/${idpedido}/estado-cocina`, {
      idestado,
    });
  }
}

