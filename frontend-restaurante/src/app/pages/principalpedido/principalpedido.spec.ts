import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed, ComponentFixture } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { appsettings } from '../../configuracion/appsettings';
import { Principalpedido } from './principalpedido';
import { Qrmesasservice } from '../../services/qrmesasservice';
import { ErrorQrMesas } from '../../services/qrmesas-pdf';

describe('Estado de mesas en Pedidos', () => {
  let fixture: ComponentFixture<Principalpedido>;
  let http: HttpTestingController;
  const url=appsettings.apiurl+'mesas';
  beforeEach(() => {
    vi.useFakeTimers();
    TestBed.configureTestingModule({ imports:[Principalpedido],providers:[provideHttpClient(),provideHttpClientTesting(),provideRouter([])] });
    http=TestBed.inject(HttpTestingController);fixture=TestBed.createComponent(Principalpedido);
    for(const ruta of ['productos','categorias','pedidos','estados-pedido']) http.expectOne(appsettings.apiurl+ruta).flush([]);
    fixture.detectChanges();vi.advanceTimersByTime(1);
  });
  afterEach(() => { fixture.destroy();http.verify({ignoreCancelled:true});vi.useRealTimers(); });
  it('muestra el número y estado de cada mesa sin depender de los productos', () => {
    http.expectOne(url).flush([{idmesa:1,numero:1,estado:'LIBRE'},{idmesa:2,numero:2,estado:'OCUPADA'}]);fixture.detectChanges();
    expect(fixture.nativeElement.querySelectorAll('.mesa-estado')).toHaveLength(2);
    expect(fixture.nativeElement.querySelectorAll('.mesa-estado.ocupada')).toHaveLength(1);
    expect(fixture.nativeElement.textContent).toContain('1 libres · 1 ocupadas');
  });
  it('refresca cada diez segundos y detiene la consulta al salir', () => {
    http.expectOne(url).flush([{idmesa:1,numero:1,estado:'OCUPADA'}]);
    vi.advanceTimersByTime(10000);
    http.expectOne(url).flush([{idmesa:1,numero:1,estado:'LIBRE'}]);fixture.detectChanges();
    expect(fixture.nativeElement.querySelectorAll('.mesa-estado.ocupada')).toHaveLength(0);
    fixture.destroy();vi.advanceTimersByTime(10000);http.expectNone(url);
  });
  it('no presenta estados antiguos como actuales si falla la actualización', () => {
    http.expectOne(url).flush([{idmesa:1,numero:1,estado:'LIBRE'}]);vi.advanceTimersByTime(10000);
    http.expectOne(url).flush({}, {status:503,statusText:'No disponible'});fixture.detectChanges();
    expect(fixture.nativeElement.querySelectorAll('.mesa-estado')).toHaveLength(0);
    expect(fixture.nativeElement.textContent).toContain('No se pudo comprobar');
    fixture.nativeElement.querySelector('.mesas-actualizar').click();
    http.expectOne(url).flush([{idmesa:1,numero:1,estado:'OCUPADA'}]);fixture.detectChanges();
    expect(fixture.nativeElement.querySelectorAll('.mesa-estado.ocupada')).toHaveLength(1);
  });
  it('muestra el error de detección de red sin descargar un PDF ni consultar más mesas', async () => {
    http.expectOne(url).flush([{idmesa:1,numero:1,estado:'LIBRE'}]);
    vi.spyOn(TestBed.inject(Qrmesasservice), 'comprobarDireccion').mockImplementation(() => {
      throw new ErrorQrMesas('No se pudo detectar la IP de la red.');
    });
    const descargar = vi.spyOn(TestBed.inject(Qrmesasservice), 'descargar');
    await fixture.componentInstance.descargarQrMesas();fixture.detectChanges();
    http.expectNone(url);
    expect(descargar).not.toHaveBeenCalled();
    expect(fixture.nativeElement.textContent).toContain('detectar la IP');
  });
  it('consulta las mesas actuales al descargar y evita dos descargas simultáneas', async () => {
    http.expectOne(url).flush([{idmesa:1,numero:1,estado:'LIBRE'}]);
    const servicio=TestBed.inject(Qrmesasservice);
    vi.spyOn(servicio,'comprobarDireccion').mockResolvedValue('http://10.214.44.129:4200');
    const descargar=vi.spyOn(servicio,'descargar').mockResolvedValue();
    const tarea=fixture.componentInstance.descargarQrMesas();
    await fixture.componentInstance.descargarQrMesas();
    const actuales=[{idmesa:99,numero:7,estado:'OCUPADA'}];
    http.expectOne(url).flush(actuales);
    await tarea;fixture.detectChanges();
    expect(descargar).toHaveBeenCalledExactlyOnceWith('http://10.214.44.129:4200',actuales);
    expect(fixture.componentInstance.descargandoQr()).toBe(false);
    expect(fixture.nativeElement.textContent).toContain('PDF de QR descargado');
  });
  it('permite reintentar cuando falla la consulta de mesas para el PDF', async () => {
    http.expectOne(url).flush([]);
    vi.spyOn(TestBed.inject(Qrmesasservice),'comprobarDireccion').mockResolvedValue('http://10.214.44.129:4200');
    const tarea=fixture.componentInstance.descargarQrMesas();
    await Promise.resolve();
    http.expectOne(url).flush({}, {status:503,statusText:'No disponible'});
    await tarea;fixture.detectChanges();
    expect(fixture.componentInstance.descargandoQr()).toBe(false);
    expect(fixture.nativeElement.textContent).toContain('No se pudo descargar el PDF');
  });
});
