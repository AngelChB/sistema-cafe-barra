import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Izipayservice } from './izipayservice';
import { appsettings } from '../configuracion/appsettings';

describe('Solicitudes de pago Izipay',()=>{
  beforeEach(()=>TestBed.configureTestingModule({providers:[provideHttpClient(),provideHttpClientTesting()]}));
  afterEach(()=>TestBed.inject(HttpTestingController).verify());
  it('obtiene CSRF antes de iniciar desde QR y solo envía el total esperado',()=>{
    const servicio=TestBed.inject(Izipayservice),http=TestBed.inject(HttpTestingController);
    servicio.iniciar(servicio.url(10,2),25).subscribe();
    http.expectOne('/api/carta-publica/csrf').flush('');
    const r=http.expectOne('/api/carta-publica/2/pedidos/10/izipay/iniciar');
    expect(r.request.body).toEqual({totalEsperado:25});expect(r.request.method).toBe('POST');r.flush({});
  });
  it('Caja usa su ruta autenticada y solicita CSRF',()=>{
    const servicio=TestBed.inject(Izipayservice),http=TestBed.inject(HttpTestingController);
    servicio.verificar(servicio.url(10)).subscribe();http.expectOne(appsettings.apiurl+'auth/csrf').flush('');
    const r=http.expectOne(appsettings.apiurl+'cobranza/pedidos/10/izipay/verificar');expect(r.request.method).toBe('POST');r.flush({});
  });
  it('rechaza cargar scripts fuera de los dominios oficiales',async()=>{
    await expect(TestBed.inject(Izipayservice).cargarSdk('https://example.test/script.js')).rejects.toThrow('no válida');
  });
  it('conserva la facturación sandbox enviada por el servidor al abrir sin formulario previo',()=>{
    let configuracion: Record<string,unknown> = {};
    class CheckoutPrueba {
      constructor(datos:{config:Record<string,unknown>}) { configuracion=datos.config; }
      LoadForm() {}
    }
    vi.stubGlobal('Izipay',CheckoutPrueba);
    try {
      const billing={firstName:'Lucho',document:'12345678'};
      TestBed.inject(Izipayservice).abrir({intento:'test',authorization:'test',keyRSA:'test',sdkUrl:'test',config:{billing}}, {},()=>{});
      expect(configuracion['billing']).toEqual(billing);
    } finally {vi.unstubAllGlobals();}
  });

});
