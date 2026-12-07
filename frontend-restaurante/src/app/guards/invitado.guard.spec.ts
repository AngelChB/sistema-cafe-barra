import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import {
  ActivatedRouteSnapshot,
  provideRouter,
  RouterStateSnapshot,
  UrlTree,
} from '@angular/router';
import { lastValueFrom, Observable } from 'rxjs';
import { invitadoGuard } from './invitado.guard';
import { appsettings } from '../configuracion/appsettings';
import { UsuarioSesion } from '../models/UsuarioSesion';
import { autenticacionInterceptor } from '../interceptors/autenticacion.interceptor';

const URL_SESION = `${appsettings.apiurl}auth/sesion`;
const SESION: UsuarioSesion = {
  idusuario: 9,
  nombre: 'admin',
  login: 'admin',
  roles: ['ADMINISTRADOR'],
  opciones: [{ idopcion: 1, nombre: 'Cocina', endpoint: '/cocina', orden: 1 }],
};

function ejecutarGuard(): Promise<boolean | UrlTree> {
  const guardado = TestBed.runInInjectionContext(() =>
    invitadoGuard(
      {} as ActivatedRouteSnapshot,
      { url: '/login' } as RouterStateSnapshot,
    ),
  ) as Observable<boolean | UrlTree>;

  return lastValueFrom(guardado);
}

describe('invitadoGuard', () => {
  let controlador: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([autenticacionInterceptor])),
        provideHttpClientTesting(),
        provideRouter([{ path: 'cocina', data: { opcion: true }, children: [] }]),
      ],
    });
    controlador = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controlador.verify());

  it('envía a la primera opción permitida si ya hay sesión activa', async () => {
    const promesa = ejecutarGuard();

    const consulta = controlador.expectOne(URL_SESION);
    consulta.flush(SESION);

    const respuesta = await promesa;
    expect(respuesta instanceof UrlTree).toBe(true);
    expect((respuesta as UrlTree).toString()).toBe('/cocina');
  });

  it('permite mostrar el login cuando no hay sesión', async () => {
    const promesa = ejecutarGuard();

    const consulta = controlador.expectOne(URL_SESION);
    consulta.flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(await promesa).toBe(true);
  });
});
