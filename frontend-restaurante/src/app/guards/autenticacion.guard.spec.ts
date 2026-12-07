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
import { autenticacionGuard } from './autenticacion.guard';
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

function ejecutarGuard(rutaDestino: string): Promise<boolean | UrlTree> {
  const guardado = TestBed.runInInjectionContext(() =>
    autenticacionGuard(
      {} as ActivatedRouteSnapshot,
      { url: rutaDestino } as RouterStateSnapshot,
    ),
  ) as Observable<boolean | UrlTree>;

  return lastValueFrom(guardado);
}

describe('autenticacionGuard', () => {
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

  it('permite el paso cuando el backend reporta sesión activa', async () => {
    const promesa = ejecutarGuard('/cocina');

    const consulta = controlador.expectOne(URL_SESION);
    expect(consulta.request.method).toBe('GET');
    expect(consulta.request.withCredentials).toBe(true);
    consulta.flush(SESION);

    expect(await promesa).toBe(true);
  });

  it('redirige una URL sin permiso a la primera opción autorizada', async () => {
    const promesa = ejecutarGuard('/pedidos');
    controlador.expectOne(URL_SESION).flush(SESION);
    expect((await promesa as UrlTree).toString()).toBe('/cocina');
  });

  it('lleva las cuentas sin opciones válidas a la pantalla de acceso limitado', async () => {
    const sesion = { ...SESION, opciones: [{ ...SESION.opciones[0], endpoint: '/login' }] };
    const intento = ejecutarGuard('/cocina');
    controlador.expectOne(URL_SESION).flush(sesion);
    expect((await intento as UrlTree).toString()).toBe('/');

    const accesoLimitado = ejecutarGuard('/');
    controlador.expectOne(URL_SESION).flush(sesion);
    expect(await accesoLimitado).toBe(true);
  });

  it('redirige a /login cuando no hay sesión', async () => {
    const promesa = ejecutarGuard('/cocina');

    const consulta = controlador.expectOne(URL_SESION);
    consulta.flush(null, { status: 401, statusText: 'Unauthorized' });

    const respuesta = await promesa;
    expect(respuesta instanceof UrlTree).toBe(true);
    expect((respuesta as UrlTree).toString()).toBe('/login');
  });

  it('redirige a /login si la consulta falla internamente', async () => {
    const promesa = ejecutarGuard('/pedidos');

    const consulta = controlador.expectOne(URL_SESION);
    consulta.error(new ProgressEvent('error de red'));

    const respuesta = await promesa;
    expect(respuesta instanceof UrlTree).toBe(true);
    expect((respuesta as UrlTree).toString()).toBe('/login');
  });
});
