import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map } from 'rxjs';
import { rutaFotoProducto } from './productoservice';
import { appsettings } from '../configuracion/appsettings';
import {
  ComprobanteInterno, DetalleCobranza, PagoCobranzaConfirmado, PagoResumenCobranza,
  PedidoCobranza, RegistroPagoCobranza,
} from '../models/PedidoCobranza';

@Injectable({ providedIn: 'root' })
export class Cobranzaservice {
  private readonly http = inject(HttpClient);
  private readonly url = appsettings.apiurl + 'cobranza';
  private readonly pendientes = this.url + '/pendientes';

  listarPendientes() {
    return this.http.get<PedidoCobranza[]>(this.pendientes);
  }

  listarPagados() {
    return this.http.get<PagoResumenCobranza[]>(this.url + '/pagados');
  }

  consultarPendiente(idpedido: number) {
    return this.http.get<DetalleCobranza>(this.pendientes + '/' + idpedido).pipe(
      map((detalle) => ({
        ...detalle,
        lineas: detalle.lineas.map((linea) => ({ ...linea, urlimg: rutaFotoProducto(linea.urlimg) })),
      })),
    );
  }

  registrarPago(idpedido: number, datos: RegistroPagoCobranza) {
    return this.http.post<PagoCobranzaConfirmado>(this.pendientes + '/' + idpedido + '/pago', datos);
  }

  consultarComprobante(idpedido: number, idpago: number) {
    return this.http.get<ComprobanteInterno>(
      this.url + '/pedidos/' + idpedido + '/pagos/' + idpago + '/comprobante',
    );
  }
}
