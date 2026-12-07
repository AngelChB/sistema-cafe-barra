import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { BehaviorSubject } from 'rxjs';
import { Seguimientoqr } from './seguimientoqr';

describe('Seguimiento privado del pedido QR', () => {
  let fixture:ComponentFixture<Seguimientoqr>;
  let http:HttpTestingController;
  let parametros:BehaviorSubject<ReturnType<typeof convertToParamMap>>;
  const url='/api/carta-publica/1/pedidos/88/estado';
  beforeEach(() => {
    vi.useFakeTimers();
    parametros=new BehaviorSubject(convertToParamMap({mesa:'1',pedido:'88'}));
    TestBed.configureTestingModule({imports:[Seguimientoqr],providers:[provideHttpClient(),provideHttpClientTesting(),provideRouter([]),
      {provide:ActivatedRoute,useValue:{paramMap:parametros}},
    ]});
    http=TestBed.inject(HttpTestingController);
  });
  afterEach(() => {
    fixture?.destroy();
    try {http.verify({ignoreCancelled:true});}finally {vi.useRealTimers();}
  });
  function iniciar() {
    fixture=TestBed.createComponent(Seguimientoqr);fixture.detectChanges();vi.advanceTimersByTime(1);
  }
  function recibir(estado:string) {
    http.expectOne(url).flush({idpedido:88,mesa:1,estado});fixture.detectChanges();
  }

  it('muestra todas las etapas y actualiza el estado cada diez segundos', () => {
    iniciar();recibir('POR_CONFIRMAR');expect(fixture.nativeElement.textContent).toContain('El mesero revisará');
    expect(fixture.nativeElement.textContent).toContain('#P00088');
    for(const [estado,nombre] of [['PENDIENTE','Aceptado'],['EN_PREPARACION','En preparación'],['LISTO','Listo'],['EN_CAMINO','En camino a la mesa'],['ENTREGADO','Entregado']]) {
      vi.advanceTimersByTime(10000);recibir(estado);
      expect(fixture.nativeElement.querySelector('.estado-actual h2').textContent).toBe(nombre);
      expect(fixture.nativeElement.querySelector('[aria-current=step]').textContent).toContain(nombre);
    }
  });
  it.each(['PAGADO','CANCELADO'])('detiene las consultas al recibir %s', estado => {
    iniciar();recibir(estado);vi.advanceTimersByTime(30000);http.expectNone(url);
    expect(fixture.nativeElement.querySelector('.actualizar')).toBeNull();
    if(estado==='CANCELADO') {
      expect(fixture.nativeElement.querySelector('.cancelado')).not.toBeNull();
      expect(fixture.nativeElement.querySelector('.etapas')).toBeNull();
    }
  });
  it('conserva la última información si se pierde conexión y vuelve a intentar', () => {
    iniciar();recibir('EN_PREPARACION');vi.advanceTimersByTime(10000);
    http.expectOne(url).flush({}, {status:503,statusText:'Sin conexión'});fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Última información recibida');
    expect(fixture.nativeElement.querySelector('.estado-actual h2').textContent).toBe('En preparación');
    vi.advanceTimersByTime(10000);recibir('LISTO');
    expect(fixture.nativeElement.querySelector('.error-seguimiento')).toBeNull();
    expect(fixture.nativeElement.querySelector('.estado-actual h2').textContent).toBe('Listo');
  });
  it('explica la restricción de navegador sin revelar un pedido ajeno y permite reintentar', () => {
    iniciar();http.expectOne(url).flush({}, {status:404,statusText:'No disponible'});fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('navegador desde el que lo enviaste');
    expect(fixture.nativeElement.querySelector('.codigo-pedido')).toBeNull();
    vi.advanceTimersByTime(10000);http.expectNone(url);
    fixture.nativeElement.querySelector('.actualizar').click();vi.advanceTimersByTime(1);recibir('PENDIENTE');
    expect(fixture.nativeElement.querySelector('.estado-actual h2').textContent).toBe('Aceptado');
  });
  it('no consulta enlaces con identificadores inválidos', () => {
    parametros.next(convertToParamMap({mesa:'1',pedido:'abc'}));iniciar();http.expectNone(url);
    expect(fixture.nativeElement.textContent).toContain('enlace de seguimiento no es válido');
  });
  it('cancela la consulta anterior al cambiar de enlace y al salir', () => {
    iniciar();const anterior=http.expectOne(url);
    parametros.next(convertToParamMap({mesa:'2',pedido:'99'}));vi.advanceTimersByTime(1);
    expect(anterior.cancelled).toBe(true);const nueva=http.expectOne('/api/carta-publica/2/pedidos/99/estado');
    fixture.destroy();expect(nueva.cancelled).toBe(true);
    vi.advanceTimersByTime(10000);http.expectNone('/api/carta-publica/2/pedidos/99/estado');
  });
  it('no inicia otra consulta mientras espera la respuesta', () => {
    iniciar();const pendiente=http.expectOne(url);vi.advanceTimersByTime(10000);http.expectNone(url);
    pendiente.flush({idpedido:88,mesa:1,estado:'PENDIENTE'});fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.estado-actual h2').textContent).toBe('Aceptado');
  });
});
