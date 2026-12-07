import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { switchMap } from 'rxjs';
import { appsettings } from '../configuracion/appsettings';
import { PagoCobranzaConfirmado } from '../models/PedidoCobranza';

export interface EstadoIzipay {
  disponible: boolean; sandbox: boolean; idpedido: number; total: number;
  estado: string; pago: PagoCobranzaConfirmado | null;
  efectivo?: number; montoIzipay?: number; vuelto?: number;
  demo?: boolean; facturacion?: Partial<Record<'document' | 'phoneNumber', string>>;
}
export interface SesionIzipay {
  intento: string; authorization: string; keyRSA: string; sdkUrl: string;
  config: Record<string, unknown>;
}
export interface ResultadoIzipay { payloadHttp: string; signature: string; transactionId?: string; }
interface InstanciaIzipay {
  LoadForm(datos: {authorization: string; keyRSA: string; callbackResponse: (datos: unknown) => void}): void;
}
type VentanaIzipay = Window & { Izipay?: new (datos: {config: Record<string, unknown>}) => InstanciaIzipay };

@Injectable({providedIn: 'root'})
export class Izipayservice {
  private readonly http = inject(HttpClient);
  private carga?: Promise<void>;
  private sdkActual = '';

  url(pedido: number, mesa?: number): string {
    return mesa == null ? `${appsettings.apiurl}cobranza/pedidos/${pedido}/izipay`
      : `${appsettings.apiurl}carta-publica/${mesa}/pedidos/${pedido}/izipay`;
  }
  estado(url: string) { return this.http.get<EstadoIzipay>(url); }
  iniciar(url: string, total: number, reparto?: {efectivo:number;recibido:number;efectivoConfirmado:boolean}) {
    return this.csrf(url).pipe(switchMap(() => this.http.post<SesionIzipay>(url + '/iniciar', {totalEsperado: total, ...reparto})));
  }
  resultado(url: string, datos: ResultadoIzipay) {
    return this.csrf(url).pipe(switchMap(() => this.http.post<EstadoIzipay>(url + '/resultado', datos)));
  }
  verificar(url: string) {
    return this.csrf(url).pipe(switchMap(() => this.http.post<EstadoIzipay>(url + '/verificar', {})));
  }
  private csrf(url: string) {
    return this.http.get(url.startsWith(appsettings.apiurl + 'carta-publica/') ? appsettings.apiurl + 'carta-publica/csrf' : appsettings.apiurl + 'auth/csrf', {responseType: 'text'});
  }
  cargarSdk(url: string): Promise<void> {
    if (!['https://sandbox-checkout.izipay.pe/payments/v1/js/index.js',
      'https://checkout.izipay.pe/payments/v1/js/index.js'].includes(url)) {
      return Promise.reject(new Error('Dirección del formulario no válida.'));
    }
    if (this.sdkActual && this.sdkActual !== url) return Promise.reject(new Error('Recarga la página para cambiar de ambiente.'));
    if (this.carga) return this.carga;
    this.sdkActual = url;
    this.carga = new Promise<void>((resolve, reject) => {
      const script = document.createElement('script');
      script.src = url; script.async = true;
      script.onload = () => {
        if ((window as VentanaIzipay).Izipay) resolve();
        else { script.remove(); this.carga = undefined; this.sdkActual = ''; reject(new Error('Formulario no disponible.')); }
      };
      script.onerror = () => { script.remove(); this.carga = undefined; this.sdkActual = ''; reject(new Error('No se pudo cargar Izipay.')); };
      document.head.appendChild(script);
    });
    return this.carga;
  }
  abrir(sesion: SesionIzipay, billing: Record<string, string>, resultado: (datos: unknown) => void) {
    const Constructor = (window as VentanaIzipay).Izipay;
    if (!Constructor) throw new Error('Formulario no disponible.');
    const checkout = new Constructor({config: {...sesion.config, ...(Object.keys(billing).length ? {billing} : {})}});
    checkout.LoadForm({authorization: sesion.authorization, keyRSA: sesion.keyRSA, callbackResponse: resultado});
  }
}
