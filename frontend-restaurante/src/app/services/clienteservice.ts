import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { appsettings } from '../configuracion/appsettings';
import { ClientePedido, NuevoCliente } from '../models/Pedido';

@Injectable({
  providedIn: 'root',
})
export class Clienteservice {
  private http = inject(HttpClient);
  private miurl = appsettings.apiurl + 'clientes';

  buscarPorDni(dni: string) {
    return this.http.get<ClientePedido>(`${this.miurl}/dni/${encodeURIComponent(dni)}`);
  }

  crearcliente(cliente: NuevoCliente) {
    return this.http.post<ClientePedido>(this.miurl, cliente);
  }
}
