import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { appsettings } from '../configuracion/appsettings';
import { Consultadniservice } from './consultadniservice';

describe('Consulta DNI desde Angular', () => {
  let http: HttpTestingController;
  let servicio: Consultadniservice;
  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    servicio = TestBed.inject(Consultadniservice);
  });
  afterEach(() => http.verify());

  it('envía el DNI al backend interno sin credenciales del proveedor', () => {
    servicio.consultar('12345678').subscribe();
    const consulta = http.expectOne(appsettings.apiurl + 'clientes/consulta-dni');
    expect(consulta.request.method).toBe('POST');
    expect(consulta.request.body).toEqual({ dni: '12345678' });
    expect(consulta.request.headers.has('Authorization')).toBe(false);
    consulta.flush({ dni: '12345678', nombre: 'ANA PRUEBA', mensaje: '' });
  });

  it('solicita CSRF antes de consultar desde la mesa QR', () => {
    servicio.consultar('12345678', 1).subscribe();
    http.expectNone('/api/carta-publica/1/consulta-dni');
    http.expectOne('/api/carta-publica/csrf').flush(null);
    const consulta = http.expectOne('/api/carta-publica/1/consulta-dni');
    expect(consulta.request.method).toBe('POST');
    expect(consulta.request.body).toEqual({ dni: '12345678' });
    consulta.flush({ dni: '12345678', nombre: 'ANA PRUEBA', mensaje: '' });
  });
});
