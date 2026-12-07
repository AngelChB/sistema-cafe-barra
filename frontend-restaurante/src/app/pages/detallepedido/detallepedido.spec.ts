import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed, ComponentFixture } from '@angular/core/testing';
import { NgbActiveModal } from '@ng-bootstrap/ng-bootstrap';
import { appsettings } from '../../configuracion/appsettings';
import { Detallepedido } from './detallepedido';

describe('Registro de pedido y DNI del mesero', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<Detallepedido>;
  const url = appsettings.apiurl + 'clientes/consulta-dni';
  beforeEach(() => {
    vi.useFakeTimers();
    TestBed.configureTestingModule({ imports: [Detallepedido], providers: [
      provideHttpClient(), provideHttpClientTesting(), { provide: NgbActiveModal, useValue: {} },
    ] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Detallepedido);
    fixture.detectChanges();
    http.expectOne(appsettings.apiurl + 'mesas').flush([]);
  });
  afterEach(() => { fixture.destroy(); http.verify({ ignoreCancelled: true }); vi.useRealTimers(); });

  function dni(valor: string) {
    fixture.componentInstance.actualizarDni({ target: { value: valor } } as unknown as Event);
    vi.advanceTimersByTime(351);
  }

  it('permite seleccionar una mesa ocupada para agregar otro pedido', () => {
    fixture.componentInstance.mesas.set([{ idmesa: 1, numero: 1, estado: 'OCUPADA' }]);
    fixture.componentInstance.seleccionarMesa({target:{value:'1'}} as unknown as Event);
    expect(fixture.componentInstance.mesaSeleccionadaValida).toBe(true);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('option[value="1"]').disabled).toBe(false);
  });

  it('asocia un cliente existente conservando su identificador y teléfono', () => {
    dni('12345678');
    http.expectOne(url).flush({ dni: '12345678', nombre: 'ANA PRUEBA', idcliente: 7, telefono: '999999999', mensaje: '' });
    expect(fixture.componentInstance.clienteExistente()?.idcliente).toBe(7);
    expect(fixture.componentInstance.nombreCliente()).toBe('ANA PRUEBA');
    expect(fixture.componentInstance.telefonoCliente()).toBe('999999999');
    expect(fixture.componentInstance.clienteNuevo()).toBe(false);
  });

  it('un nombre de la API sigue siendo un cliente nuevo hasta confirmar', () => {
    dni('12345678');
    http.expectOne(url).flush({ dni: '12345678', nombre: 'ANA PRUEBA', idcliente: null, telefono: null, mensaje: '' });
    expect(fixture.componentInstance.clienteNuevo()).toBe(true);
    expect(fixture.componentInstance.clienteExistente()).toBeNull();
    expect(fixture.componentInstance.clienteListo).toBe(true);
    http.expectNone(appsettings.apiurl + 'clientes');
  });

  it('permite escribir el nombre si falla la consulta', () => {
    dni('12345678');
    http.expectOne(url).flush({}, { status: 503, statusText: 'No disponible' });
    fixture.componentInstance.actualizarNombreCliente({ target: { value: 'CLIENTE MANUAL' } } as unknown as Event);
    expect(fixture.componentInstance.clienteListo).toBe(true);
    expect(fixture.componentInstance.buscandoCliente()).toBe(false);
  });

  it('cancela la consulta anterior al cambiar el DNI', () => {
    dni('12345678');
    const anterior = http.expectOne(url);
    dni('87654321');
    expect(anterior.cancelled).toBe(true);
    http.expectOne(url).flush({ dni: '87654321', nombre: 'OTRO CLIENTE', idcliente: null, mensaje: '' });
    expect(fixture.componentInstance.nombreCliente()).toBe('OTRO CLIENTE');
  });
});
