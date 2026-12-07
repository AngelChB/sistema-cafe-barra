import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, catchError, map, of, switchMap, tap } from 'rxjs';
import { appsettings } from '../configuracion/appsettings';
import { OpcionSesion, UsuarioSesion } from '../models/UsuarioSesion';

@Injectable({ providedIn: 'root' })
export class Autenticacionservice {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly miurl = appsettings.apiurl + 'auth';
  private readonly sesionActual = signal<UsuarioSesion | null>(null);

  readonly usuarioId = computed(() => this.sesionActual()?.idusuario ?? null);

  readonly esMesero = computed(() => this.sesionActual()?.roles.includes('MESERO') ?? false);

  readonly esAdministrador = computed(() => this.sesionActual()?.roles.includes('ADMINISTRADOR') ?? false);

  readonly opciones = computed(() => {
    const sesion = this.sesionActual();
    return sesion ? this.opcionesNavegables(sesion) : [];
  });

  opcionesNavegables(sesion: UsuarioSesion): OpcionSesion[] {
    const rutas = new Set(
      this.router.config
        .filter((ruta) => {
          const rol = ruta.data?.['rol'];
          return ruta.data?.['opcion'] === true && (!rol || sesion.roles.includes(rol));
        })
        .map((ruta) => '/' + ruta.path),
    );
    return sesion.opciones.filter((opcion) => rutas.has(opcion.endpoint));
  }

  destinoSesion(sesion: UsuarioSesion): string {
    return this.opcionesNavegables(sesion)[0]?.endpoint ?? '/';
  }

  obtenerCsrf(): Observable<boolean> {
    return this.http.get(this.miurl + '/csrf', { responseType: 'text' }).pipe(map(() => true));
  }

  iniciarSesion(login: string, clave: string): Observable<UsuarioSesion> {
    return this.obtenerCsrf().pipe(
      switchMap(() => this.http.post<UsuarioSesion>(this.miurl + '/login', { login, clave })),
      switchMap((sesion) =>
        this.obtenerCsrf().pipe(
          map(() => sesion),
          catchError(() => of(sesion)),
        ),
      ),
      tap((sesion) => this.sesionActual.set(sesion)),
    );
  }

  consultarSesion(): Observable<UsuarioSesion> {
    return this.http.get<UsuarioSesion>(this.miurl + '/sesion').pipe(
      tap({
        next: (sesion) => this.sesionActual.set(sesion),
        error: () => this.sesionActual.set(null),
      }),
    );
  }

  cerrarSesion(): Observable<boolean> {
    return this.obtenerCsrf().pipe(
      switchMap(() => this.http.post(this.miurl + '/logout', null, { responseType: 'text' })),
      tap(() => this.sesionActual.set(null)),
      switchMap(() => this.obtenerCsrf().pipe(catchError(() => of(true)))),
    );
  }
}

