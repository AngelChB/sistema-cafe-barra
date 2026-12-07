import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { catchError, map, of } from 'rxjs';
import { Autenticacionservice } from '../services/autenticacionservice';

export const autenticacionGuard: CanActivateFn = (_ruta, estado) => {
  const autenticacion = inject(Autenticacionservice);
  const router = inject(Router);
  const destino = estado.url.split(/[?#]/, 1)[0];

  return autenticacion.consultarSesion().pipe(
    map((sesion) => {
      const opciones = autenticacion.opcionesNavegables(sesion);
      if (opciones.some((opcion) => opcion.endpoint === destino)
          || (destino === '/' && opciones.length === 0)) {
        return true;
      }
      return router.parseUrl(autenticacion.destinoSesion(sesion));
    }),
    catchError(() => of(router.createUrlTree(['/login']))),
  );
};
