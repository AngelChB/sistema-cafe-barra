import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { switchMap } from 'rxjs';
import { appsettings } from '../configuracion/appsettings';

export interface ResultadoDni {
  dni: string;
  nombre: string | null;
  idcliente?: number | null;
  telefono?: string | null;
  mensaje: string;
}

@Injectable({ providedIn: 'root' })
export class Consultadniservice {
  private http = inject(HttpClient);

  consultar(dni: string, mesa?: number) {
    if (mesa !== undefined) {
      return this.http.get(appsettings.apiurl + 'carta-publica/csrf', { responseType: 'text' }).pipe(
        switchMap(() => this.http.post<ResultadoDni>(`${appsettings.apiurl}carta-publica/${mesa}/consulta-dni`, { dni })),
      );
    }
    return this.http.post<ResultadoDni>(appsettings.apiurl + 'clientes/consulta-dni', { dni });
  }
}
