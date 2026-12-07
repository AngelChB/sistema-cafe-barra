import { DOCUMENT } from '@angular/common';
import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import type { MesaPedido } from '../models/Pedido';
import { comprobarOrigenQr, crearPdfMesasQr, ErrorQrMesas, esHostLocalQr } from './qrmesas-pdf';
import { appsettings } from '../configuracion/appsettings';

@Injectable({ providedIn: 'root' })
export class Qrmesasservice {
  private readonly documento = inject(DOCUMENT);
  private readonly http = inject(HttpClient);

  async comprobarDireccion(): Promise<string> {
    const actual = new URL(this.documento.location.origin);
    if (!esHostLocalQr(actual.hostname)) return comprobarOrigenQr(actual.origin);
    try {
      const red = await firstValueFrom(this.http.get<{ host: string }>(appsettings.apiurl + 'mesas/qr/red'));
      if (!red || typeof red.host !== 'string' || !/^(?:[0-9]{1,3}\.){3}[0-9]{1,3}$/.test(red.host)) {
        throw new ErrorQrMesas('No se pudo detectar la dirección de red de la laptop. Vuelve a intentarlo.');
      }
      actual.hostname = red.host;
      return comprobarOrigenQr(actual.origin);
    } catch (error) {
      if (error instanceof ErrorQrMesas) throw error;
      throw new ErrorQrMesas(error instanceof HttpErrorResponse && error.status === 503 && error.error?.mensaje
        ? error.error.mensaje : 'No se pudo detectar la red. Comprueba que el backend esté iniciado y que la laptop esté conectada al Wi-Fi o a los datos compartidos.');
    }
  }

  async descargar(origen: string, mesas: readonly MesaPedido[]): Promise<void> {
    const pdf = await crearPdfMesasQr(origen, mesas);
    const host = new URL(origen).hostname.replace(/[^a-zA-Z0-9.-]/g, '-');
    await pdf.save('QR-mesas-RESTAURANTE-' + host + '.pdf', { returnPromise: true });
  }
}
