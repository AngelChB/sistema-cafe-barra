import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { autenticacionInterceptor } from './autenticacion.interceptor';
import { appsettings } from '../configuracion/appsettings';

describe('autenticacionInterceptor', () => {
  let http: HttpClient;
  let controlador: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([autenticacionInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    controlador = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    controlador.verify();
    document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:01 GMT; path=/';
  });

  it('no altera las solicitudes hacia servicios externos', () => {
    http.post('https://externo.example/api/recurso', { x: 1 }).subscribe();

    const solicitud = controlador.expectOne('https://externo.example/api/recurso');
    expect(solicitud.request.withCredentials).toBe(false);
    expect(solicitud.request.headers.has('X-XSRF-TOKEN')).toBe(false);
    solicitud.flush({});
  });

  it('añade credenciales a las solicitudes hacia el backend', () => {
    http.get(`${appsettings.apiurl}productos`).subscribe();

    const solicitud = controlador.expectOne(`${appsettings.apiurl}productos`);
    expect(solicitud.request.withCredentials).toBe(true);
    solicitud.flush([]);
  });

  it('envía el token CSRF en las solicitudes que modifican datos', () => {
    document.cookie = `XSRF-TOKEN=${encodeURIComponent('token-de-prueba')}; path=/`;

    http.post(`${appsettings.apiurl}productos`, { nombre: 'Prueba' }).subscribe();

    const solicitud = controlador.expectOne(`${appsettings.apiurl}productos`);
    expect(solicitud.request.withCredentials).toBe(true);
    expect(solicitud.request.headers.get('X-XSRF-TOKEN')).toBe('token-de-prueba');
    solicitud.flush({});
  });

  it('no duplica la cabecera CSRF si ya viene en la solicitud', () => {
    document.cookie = `XSRF-TOKEN=${encodeURIComponent('otro-token')}; path=/`;

    http
      .post(`${appsettings.apiurl}pedidos`, {}, {
        headers: { 'X-XSRF-TOKEN': 'token-preexistente' },
      })
      .subscribe();

    const solicitud = controlador.expectOne(`${appsettings.apiurl}pedidos`);
    expect(solicitud.request.headers.get('X-XSRF-TOKEN')).toBe('token-preexistente');
    solicitud.flush({});
  });

  it('no añade cabecera CSRF en solicitudes GET', () => {
    document.cookie = `XSRF-TOKEN=${encodeURIComponent('algo')}; path=/`;

    http.get(`${appsettings.apiurl}auth/sesion`).subscribe();

    const solicitud = controlador.expectOne(`${appsettings.apiurl}auth/sesion`);
    expect(solicitud.request.headers.has('X-XSRF-TOKEN')).toBe(false);
    solicitud.flush(null);
  });

  it('omite la cabecera CSRF cuando la cookie no existe (el backend la entrega)', () => {
    http.post(`${appsettings.apiurl}auth/login`, { usuario: 'a', clave: 'b' }).subscribe();

    const solicitud = controlador.expectOne(`${appsettings.apiurl}auth/login`);
    expect(solicitud.request.headers.has('X-XSRF-TOKEN')).toBe(false);
    solicitud.flush({});
  });
});
