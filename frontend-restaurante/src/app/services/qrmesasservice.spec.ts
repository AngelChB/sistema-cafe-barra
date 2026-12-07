import { DOCUMENT } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Qrmesasservice } from './qrmesasservice';
import { appsettings } from '../configuracion/appsettings';

describe('Detección automática de red para los QR', () => {
  let http: HttpTestingController;
  let servicio: Qrmesasservice;
  const ubicacion = { origin: 'http://localhost:4200' };
  const url = appsettings.apiurl + 'mesas/qr/red';
  beforeEach(() => {
    ubicacion.origin = 'http://localhost:4200';
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(),
      { provide: DOCUMENT, useValue: { location: ubicacion } }] });
    http = TestBed.inject(HttpTestingController);
    servicio = TestBed.inject(Qrmesasservice);
  });
  afterEach(() => http.verify());

  it('permite descargar desde localhost conservando el puerto del frontend', async () => {
    const direccion = servicio.comprobarDireccion();
    http.expectOne(url).flush({ host: '10.214.44.129' });
    expect(await direccion).toBe('http://10.214.44.129:4200');
  });

  it('vuelve a detectar la IP en cada descarga cuando cambia la red', async () => {
    const primera = servicio.comprobarDireccion();
    http.expectOne(url).flush({ host: '10.214.44.129' });
    expect(await primera).toBe('http://10.214.44.129:4200');
    const segunda = servicio.comprobarDireccion();
    http.expectOne(url).flush({ host: '192.168.1.25' });
    expect(await segunda).toBe('http://192.168.1.25:4200');
  });

  it('conserva el enlace de red o público utilizado sin consultar otra IP', async () => {
    ubicacion.origin = 'https://restaurante.example.com';
    expect(await servicio.comprobarDireccion()).toBe('https://restaurante.example.com');
    ubicacion.origin = 'http://10.214.44.129:4200';
    expect(await servicio.comprobarDireccion()).toBe('http://10.214.44.129:4200');
    http.expectNone(url);
  });

  it('informa cuando la laptop no tiene conexión de red', async () => {
    const direccion = servicio.comprobarDireccion();
    const rechazo = expect(direccion).rejects.toThrow('Conecta la laptop');
    http.expectOne(url).flush({ mensaje: 'Conecta la laptop al Wi-Fi.' }, { status: 503, statusText: 'No disponible' });
    await rechazo;
  });

  it('rechaza respuestas que no contienen una IP válida', async () => {
    const direccion = servicio.comprobarDireccion();
    const rechazo = expect(direccion).rejects.toThrow('detectar la dirección');
    http.expectOne(url).flush({ host: 'https://otro.example' });
    await rechazo;
  });
});
