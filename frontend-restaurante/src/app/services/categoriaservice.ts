import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { appsettings } from '../configuracion/appsettings';
import { Categoria } from '../models/Categoria';

@Injectable({
  providedIn: 'root',
})
export class Categoriaservice {
  private http = inject(HttpClient);
  private miurl = appsettings.apiurl + 'categorias';

  listarcategorias() {
    return this.http.get<Categoria[]>(this.miurl);
  }
}
