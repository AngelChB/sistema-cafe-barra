import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Pedidosqrservice, SolicitudQr } from './pedidosqrservice';

describe('Envíos QR sin duplicados', () => {
  let http:HttpTestingController;
  let servicio:Pedidosqrservice;
  const datos:SolicitudQr={nombre:'CLIENTE',dni:'12345678',notas:'',productos:[{idproducto:1,cantidad:2}]};
  beforeEach(() => {
    TestBed.configureTestingModule({providers:[provideHttpClient(),provideHttpClientTesting()]});
    http=TestBed.inject(HttpTestingController);servicio=TestBed.inject(Pedidosqrservice);
  });
  afterEach(() => http.verify());
  function enviar(body=datos,mesa=1) {
    servicio.enviar(mesa,body).subscribe({error:()=>{}});
    http.expectOne('/api/carta-publica/csrf').flush(null);
    return http.expectOne(`/api/carta-publica/${mesa}/pedidos`);
  }
  it('incluye una clave aleatoria y la conserva al reintentar tras un error', () => {
    const primero=enviar();const clave=primero.request.headers.get('Idempotency-Key');
    expect(clave).toMatch(/^[a-f0-9]{32}$/);
    primero.flush({}, {status:503,statusText:'Respuesta perdida'});
    const segundo=enviar();expect(segundo.request.headers.get('Idempotency-Key')).toBe(clave);
    segundo.flush({idpedido:88});
  });
  it('pedir nuevamente después de un envío confirmado usa otra clave', () => {
    const primero=enviar();const clave=primero.request.headers.get('Idempotency-Key');primero.flush({idpedido:88});
    const segundo=enviar();expect(segundo.request.headers.get('Idempotency-Key')).not.toBe(clave);segundo.flush({idpedido:89});
  });
  it('cambiar productos o mesa cambia la clave', () => {
    const primero=enviar();const clave=primero.request.headers.get('Idempotency-Key');
    primero.flush({}, {status:503,statusText:'Error'});
    const segundo=enviar({...datos,productos:[{idproducto:1,cantidad:3}]},2);
    expect(segundo.request.headers.get('Idempotency-Key')).not.toBe(clave);segundo.flush({idpedido:89});
  });
  it('Seguir pidiendo inicia otro envío aunque el anterior tuviera una respuesta incierta', () => {
    const primero=enviar();const clave=primero.request.headers.get('Idempotency-Key');
    primero.flush({}, {status:503,statusText:'Error'});servicio.nuevoPedido();
    const segundo=enviar();expect(segundo.request.headers.get('Idempotency-Key')).not.toBe(clave);segundo.flush({idpedido:89});
  });
  it('dos envíos concurrentes con los mismos datos llevan la misma clave', () => {
    const primero=enviar();const segundo=enviar();
    expect(segundo.request.headers.get('Idempotency-Key')).toBe(primero.request.headers.get('Idempotency-Key'));
    primero.flush({idpedido:88});segundo.flush({idpedido:88});
  });
});
