import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting,HttpTestingController } from '@angular/common/http/testing';
import { Cajaservice } from './cajaservice';
import { appsettings } from '../configuracion/appsettings';
describe('API de caja',()=>{
  beforeEach(()=>TestBed.configureTestingModule({providers:[provideHttpClient(),provideHttpClientTesting()]}));
  afterEach(()=>TestBed.inject(HttpTestingController).verify());
  it('obtiene CSRF y envía revisión esperada al cerrar',()=>{
    const servicio=TestBed.inject(Cajaservice),http=TestBed.inject(HttpTestingController);servicio.cerrar(1,99,'Falta un sol',100).subscribe();
    http.expectOne(appsettings.apiurl+'auth/csrf').flush('');const r=http.expectOne(appsettings.apiurl+'cobranza/caja/cerrar');expect(r.request.body).toEqual({turno:1,contado:99,nota:'Falta un sol',esperado:100});r.flush({});
  });
  it('envía fechas y selección de pruebas al consultar estadísticas',()=>{
    const servicio=TestBed.inject(Cajaservice),http=TestBed.inject(HttpTestingController);servicio.estadisticas('2026-11-21','2026-11-27',false).subscribe();
    const r=http.expectOne(r=>r.url===appsettings.apiurl+'cobranza/estadisticas');expect(r.request.params.get('pruebas')).toBe('false');expect(r.request.params.get('desde')).toBe('2026-11-21');r.flush({});
  });
});
