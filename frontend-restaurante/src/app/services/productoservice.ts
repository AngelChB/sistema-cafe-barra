import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map } from 'rxjs';
import { appsettings } from '../configuracion/appsettings';
import { Producto } from '../models/Producto';

@Injectable({
  providedIn: 'root',
})
export class Productoservice {
  private http = inject(HttpClient);
  private miurl = appsettings.apiurl + 'productos';

  listarproductos() {
    return this.http.get<Producto[]>(this.miurl).pipe(map((productos) => productos.map((producto) => this.conRutaFoto(producto))));
  }

  crearproducto(producto: Omit<Producto, 'idproducto'>, foto?: File) {
    return this.http.post<Producto>(this.miurl, this.cuerpo(producto, foto))
      .pipe(map((guardado) => this.conRutaFoto(guardado)));
  }

  actualizarproducto(producto: Producto, foto?: File) {
    return this.http.put<Producto>(
      `${this.miurl}/${producto.idproducto}`,
      this.cuerpo(producto, foto),
    ).pipe(map((guardado) => this.conRutaFoto(guardado)));
  }

  private cuerpo(producto: Omit<Producto, 'idproducto'>, foto?: File) {
    if (!foto) return producto;
    const datos = new FormData();
    datos.append('producto', new Blob([JSON.stringify(producto)], { type: 'application/json' }));
    datos.append('foto', foto);
    return datos;
  }

  private conRutaFoto(producto: Producto): Producto {
    return { ...producto, urlimg: rutaFotoProducto(producto.urlimg) };
  }
}

export function rutaFotoProducto(ruta?: string | null): string | null | undefined {
  return ruta?.startsWith('/productos/fotos/') || ruta?.startsWith('/carta-publica/fotos/')
    ? appsettings.apiurl + ruta.slice(1) : ruta;
}
