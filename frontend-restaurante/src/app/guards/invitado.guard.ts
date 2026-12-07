import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { catchError, map, of } from 'rxjs';
import { Autenticacionservice } from '../services/autenticacionservice';

export const invitadoGuard: CanActivateFn = () => {
  const autenticacion = inject(Autenticacionservice);
  const router = inject(Router);

  return autenticacion.consultarSesion().pipe(
    map((sesion) => router.parseUrl(autenticacion.destinoSesion(sesion))),
    catchError(() => of(true)),
  );
};
