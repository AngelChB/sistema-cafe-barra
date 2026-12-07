import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { BehaviorSubject } from 'rxjs';
import { PedidoClienteQr } from '../../services/pedidosqrservice';
import { Mispedidosqr } from './mispedidosqr';

const pedido=(idpedido=88,estado='PENDIENTE'):PedidoClienteQr=>({idpedido,mesa:1,fecha:'2026-11-18T12:00:00',estado,
  total:16,productos:[{idpedido,nombre:'Café',cantidad:2,precioUnitario:8}]});

describe('Mis pedidos de la carta QR', () => {
  let http:HttpTestingController;
  let fixture:ComponentFixture<Mispedidosqr>;
  let parametros:BehaviorSubject<ReturnType<typeof convertToParamMap>>;
  const url='/api/carta-publica/1/mis-pedidos';
  beforeEach(() => {
    vi.useFakeTimers();parametros=new BehaviorSubject(convertToParamMap({mesa:'1'}));
    TestBed.configureTestingModule({imports:[Mispedidosqr],providers:[provideHttpClient(),provideHttpClientTesting(),provideRouter([]),
      {provide:ActivatedRoute,useValue:{paramMap:parametros}},
    ]});http=TestBed.inject(HttpTestingController);
  });
  afterEach(() => { fixture?.destroy();try{http.verify({ignoreCancelled:true});}finally{vi.useRealTimers();} });
  function iniciar(){fixture=TestBed.createComponent(Mispedidosqr);fixture.detectChanges();vi.advanceTimersByTime(1);}
  function recibir(pedidos:PedidoClienteQr[]){http.expectOne(url).flush(pedidos);fixture.detectChanges();}

  it('muestra productos, total, códigos, estados y enlaces de varios pedidos', () => {
    iniciar();recibir([pedido(),pedido(89,'POR_CONFIRMAR')]);
    const texto=fixture.nativeElement.textContent;
    expect(texto).toContain('#P00088');expect(texto).toContain('#P00089');expect(texto).toContain('2 × Café');
    expect(texto).toContain('16.00');expect(texto).toContain('Aceptado');expect(texto).toContain('Por confirmar');
    expect(fixture.nativeElement.querySelector('.ver-estado').getAttribute('href')).toBe('/carta/1/pedido/88');
    expect(fixture.nativeElement.querySelector('.volver-carta').getAttribute('href')).toBe('/carta/1');
  });
  it('muestra el estado actualizado sin perder los pedidos anteriores', () => {
    iniciar();recibir([pedido()]);vi.advanceTimersByTime(10000);recibir([pedido(88,'PAGADO'),pedido(89,'EN_PREPARACION')]);
    expect(fixture.nativeElement.querySelectorAll('.pedido-propio')).toHaveLength(2);
    expect(fixture.nativeElement.textContent).toContain('Pagado');expect(fixture.nativeElement.textContent).toContain('En preparación');
  });
  it('explica el alcance de la sesión si la lista está vacía', () => {
    iniciar();recibir([]);expect(fixture.nativeElement.querySelector('.sin-pedidos').textContent).toContain('tu sesión');
    expect(fixture.nativeElement.querySelector('.volver-carta')).not.toBeNull();
  });
  it('marca la información anterior si falla la conexión y permite actualizar', () => {
    iniciar();recibir([pedido()]);vi.advanceTimersByTime(10000);
    http.expectOne(url).flush({}, {status:503,statusText:'Sin conexión'});fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Última información recibida');
    fixture.nativeElement.querySelector('.actualizar').click();recibir([pedido(88,'LISTO')]);
    expect(fixture.nativeElement.querySelector('.error-seguimiento')).toBeNull();
    expect(fixture.nativeElement.textContent).toContain('Listo');
  });
  it('cancela consultas al cambiar de mesa y al cerrar la pantalla', () => {
    iniciar();const anterior=http.expectOne(url);parametros.next(convertToParamMap({mesa:'2'}));vi.advanceTimersByTime(1);
    expect(anterior.cancelled).toBe(true);const nueva=http.expectOne('/api/carta-publica/2/mis-pedidos');
    fixture.destroy();expect(nueva.cancelled).toBe(true);vi.advanceTimersByTime(10000);http.expectNone('/api/carta-publica/2/mis-pedidos');
  });
  it('no consulta identificadores de mesa inválidos', () => {
    parametros.next(convertToParamMap({mesa:'abc'}));iniciar();http.expectNone(url);
    expect(fixture.nativeElement.textContent).toContain('mesa no es válido');
  });
});
