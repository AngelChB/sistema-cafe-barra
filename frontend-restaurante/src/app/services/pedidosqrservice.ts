import { appsettings } from '../configuracion/appsettings';
import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { switchMap, tap } from 'rxjs';

export interface CuentaMesaPublica { cuenta: number | null; clienteRegistrado: boolean; }

export interface SolicitudQr {
  cuenta?: number | null;
  nombre: string; dni: string; notas: string;
  productos: { idproducto: number; cantidad: number }[];
}
export interface PedidoClienteQr {
  idpedido: number; mesa: number; fecha: string; estado: string; total: number;
  productos: { idpedido: number; nombre: string; cantidad: number; precioUnitario: number }[];
}

@Injectable({ providedIn: 'root' })
export class Pedidosqrservice {
  private readonly http = inject(HttpClient);
  private intento: { firma: string; clave: string } | null = null;

  enviar(mesa: number, datos: SolicitudQr) {
    const firma = mesa + ':' + JSON.stringify(datos);
    if (this.intento?.firma !== firma) {
      const bytes = crypto.getRandomValues(new Uint8Array(16));
      this.intento = { firma, clave: Array.from(bytes, valor => valor.toString(16).padStart(2, '0')).join('') };
    }
    const intento = this.intento!;
    return this.http.get(appsettings.apiurl + 'carta-publica/csrf', { responseType: 'text' }).pipe(
      switchMap(() => this.http.post<{ idpedido: number }>(`${appsettings.apiurl}carta-publica/${mesa}/pedidos`, datos,
        { headers: { 'Idempotency-Key': intento.clave } })),
      tap(() => { if (this.intento === intento) this.intento = null; }),
    );
  }

  listar(mesa: number) {
    return this.http.get<PedidoClienteQr[]>(`${appsettings.apiurl}carta-publica/${mesa}/mis-pedidos`);
  }

  consultarCuenta(mesa: number) {
    return this.http.get<CuentaMesaPublica>(`${appsettings.apiurl}carta-publica/${mesa}/cuenta`);
  }

  nuevoPedido() { this.intento = null; }
}
