import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { TestBed } from '@angular/core/testing';
import { catchError, lastValueFrom, of } from 'rxjs';
import { Autenticacionservice } from './autenticacionservice';
import { autenticacionInterceptor } from '../interceptors/autenticacion.interceptor';
import { appsettings } from '../configuracion/appsettings';
import { UsuarioSesion } from '../models/UsuarioSesion';

const URL_CSRF = `${appsettings.apiurl}auth/csrf`;
const URL_LOGIN = `${appsettings.apiurl}auth/login`;
const URL_SESION = `${appsettings.apiurl}auth/sesion`;
const URL_LOGOUT = `${appsettings.apiurl}auth/logout`;

const SESION: UsuarioSesion = {
  idusuario: 9,
  nombre: 'admin',
  login: 'admin',
  roles: ['ADMINISTRADOR'],
  opciones: [],
};

const SIN_CONTENIDO = { status: 204, statusText: 'No Content' } as const;

describe('Autenticacionservice', () => {
  let servicio: Autenticacionservice;
  let controlador: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([autenticacionInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    servicio = TestBed.inject(Autenticacionservice);
    controlador = TestBed.inject(HttpTestingController);
    document.cookie = `XSRF-TOKEN=${encodeURIComponent('token-inicial')}; path=/`;
  });

  afterEach(() => {
    controlador.verify();
    document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:01 GMT; path=/';
  });

  it('iniciarSesion: pide CSRF, autentica con las credenciales y renueva el CSRF', async () => {
    const captura: { error?: unknown } = {};
    const promesa = lastValueFrom(
      servicio.iniciarSesion('admin', 'Clave-Correcta-2026').pipe(
        catchError((error) => of((captura.error = error))),
      ),
    );

    const csrfInicial = controlador.expectOne(URL_CSRF);
    expect(csrfInicial.request.method).toBe('GET');
    csrfInicial.flush('', SIN_CONTENIDO);

    const login = controlador.expectOne(URL_LOGIN);
    expect(login.request.method).toBe('POST');
    expect(login.request.body).toEqual({ login: 'admin', clave: 'Clave-Correcta-2026' });
    expect(login.request.withCredentials).toBe(true);
    expect(login.request.headers.get('X-XSRF-TOKEN')).toBe('token-inicial');
    login.flush(SESION);

    controlador.expectOne(URL_CSRF).flush('', SIN_CONTENIDO);

    const sesion = await promesa;
    expect(captura.error).toBeUndefined();
    expect(sesion).toEqual(SESION);
  });

  it('iniciarSesion con credenciales incorrectas: falla sin intentos adicionales', async () => {
    const captura: { error?: unknown } = {};
    const promesa = lastValueFrom(
      servicio.iniciarSesion('admin', 'Incorrecta-999').pipe(
        catchError((error) => of((captura.error = error))),
      ),
    );

    controlador.expectOne(URL_CSRF).flush('', SIN_CONTENIDO);
    const login = controlador.expectOne(URL_LOGIN);
    login.flush({ mensaje: 'Usuario o contraseña incorrectos.' }, { status: 401, statusText: 'Unauthorized' });

    await promesa;
    expect((captura.error as { status?: number }).status).toBe(401);
  });

  it('consultarSesion: consulta la sesión autenticada', async () => {
    const promesa = lastValueFrom(servicio.consultarSesion());

    const consulta = controlador.expectOne(URL_SESION);
    expect(consulta.request.method).toBe('GET');
    expect(consulta.request.withCredentials).toBe(true);
    expect(consulta.request.headers.has('X-XSRF-TOKEN')).toBe(false);
    consulta.flush(SESION);

    expect(await promesa).toEqual(SESION);
  });

  it('cerrarSesion: refresca CSRF, cierra sesión y renueva el CSRF', async () => {
    const captura: { error?: unknown } = {};
    const promesa = lastValueFrom(
      servicio.cerrarSesion().pipe(
        catchError((error) => of((captura.error = error))),
      ),
    );

    controlador.expectOne(URL_CSRF).flush('', SIN_CONTENIDO);

    const salida = controlador.expectOne(URL_LOGOUT);
    expect(salida.request.method).toBe('POST');
    expect(salida.request.withCredentials).toBe(true);
    expect(salida.request.headers.get('X-XSRF-TOKEN')).toBe('token-inicial');
    salida.flush('', SIN_CONTENIDO);

    controlador.expectOne(URL_CSRF).flush('', SIN_CONTENIDO);

    expect(await promesa).toBe(true);
    expect(captura.error).toBeUndefined();
  });

  it('conserva el error si el servidor rechaza el cierre', async () => {
    const promesa = lastValueFrom(servicio.cerrarSesion());
    controlador.expectOne(URL_CSRF).flush('', SIN_CONTENIDO);
    controlador.expectOne(URL_LOGOUT).flush({}, { status: 403, statusText: 'Forbidden' });

    await expect(promesa).rejects.toMatchObject({ status: 403 });
  });

  it('obtenerCsrf: consulta el endpoint público', async () => {
    const promesa = lastValueFrom(servicio.obtenerCsrf());

    const peticion = controlador.expectOne(URL_CSRF);
    expect(peticion.request.method).toBe('GET');
    peticion.flush('', SIN_CONTENIDO);

    expect(await promesa).toBe(true);
  });
});
