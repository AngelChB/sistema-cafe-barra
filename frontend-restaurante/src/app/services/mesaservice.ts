import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { appsettings } from '../configuracion/appsettings';
import { MesaPedido } from '../models/Pedido';

@Injectable({
  providedIn: 'root',
})
export class Mesaservice {
  private http = inject(HttpClient);
  private miurl = appsettings.apiurl + 'mesas';

  listarmesas() {
    return this.http.get<MesaPedido[]>(this.miurl);
  }
}
