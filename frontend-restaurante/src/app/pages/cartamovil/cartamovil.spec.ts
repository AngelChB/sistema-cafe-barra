import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed, ComponentFixture } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { Cartamovil } from './cartamovil';

describe('Autocompletar DNI de la carta QR', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<Cartamovil>;
  beforeEach(() => {
    vi.useFakeTimers();
    vi.spyOn(window, 'scrollTo').mockImplementation(() => {});
    TestBed.configureTestingModule({ imports: [Cartamovil], providers: [
      provideHttpClient(), provideHttpClientTesting(), provideRouter([]),
      { provide: ActivatedRoute, useValue: { paramMap: of(convertToParamMap({ mesa: '1' })) } },
    ] });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Cartamovil);
    http.expectOne('/api/carta-publica/1').flush({ mesa: 1, productos: [{ idproducto: 1, nombre: 'Café', precio: 8,
      disponible: true, categoria: { idcategoria: 1, nombre: 'Bebidas' } }] });
    fixture.detectChanges();
    fixture.nativeElement.querySelector('.tarjeta-producto').click();
    fixture.detectChanges();
    fixture.nativeElement.querySelector('.acciones button').click();
    http.expectOne('/api/carta-publica/1/cuenta').flush({cuenta:null,clienteRegistrado:false});
    fixture.detectChanges();
  });
  afterEach(() => { fixture.destroy(); http.verify({ ignoreCancelled: true }); vi.useRealTimers(); vi.restoreAllMocks(); });

  function escribir(selector: string, valor: string) {
    const input = fixture.nativeElement.querySelector(selector) as HTMLInputElement;
    input.value = valor;
    input.dispatchEvent(new Event('input'));
    vi.advanceTimersByTime(351);
    fixture.detectChanges();
  }

  it('bloquea el doble clic y conserva el pedido al seguir pidiendo', () => {
    escribir('#dni-cliente', '12345678');
    http.expectOne('/api/carta-publica/csrf').flush(null);
    http.expectOne('/api/carta-publica/1/consulta-dni').flush({dni:'12345678',nombre:'CLIENTE PRUEBA',mensaje:''});
    fixture.detectChanges();const enviar=fixture.nativeElement.querySelector('button[type=submit]');
    enviar.click();enviar.click();
    http.expectOne('/api/carta-publica/csrf').flush(null);
    const solicitud=http.expectOne('/api/carta-publica/1/pedidos');
    expect(solicitud.request.headers.get('Idempotency-Key')).toMatch(/^[a-f0-9]{32}$/);
    solicitud.flush({idpedido:88});fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.mis-pedidos-resumen').getAttribute('href')).toBe('/carta/1/mis-pedidos');
    const seguir=[...fixture.nativeElement.querySelectorAll('button')].find((boton:any)=>boton.textContent.includes('Seguir pidiendo')) as HTMLButtonElement;
    seguir.click();fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.mis-pedidos-acceso a').getAttribute('href')).toBe('/carta/1/mis-pedidos');
    http.expectNone('/api/carta-publica/1/pedidos');
  });

  it('ofrece el enlace privado al pedido recién enviado', () => {
    escribir('#dni-cliente', '12345678');
    http.expectOne('/api/carta-publica/csrf').flush(null);
    http.expectOne('/api/carta-publica/1/consulta-dni').flush({dni:'12345678',nombre:'CLIENTE PRUEBA',mensaje:''});
    fixture.detectChanges();fixture.nativeElement.querySelector('button[type=submit]').click();
    http.expectOne('/api/carta-publica/csrf').flush(null);
    http.expectOne('/api/carta-publica/1/pedidos').flush({idpedido:88});fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.enlace-seguimiento').getAttribute('href')).toBe('/carta/1/pedido/88');
    expect(fixture.nativeElement.textContent).toContain('#P00088');
  });

  it('completa el nombre y permite corregirlo antes de enviar', () => {
    escribir('#dni-cliente', '12345678');
    http.expectOne('/api/carta-publica/csrf').flush(null);
    http.expectOne('/api/carta-publica/1/consulta-dni').flush({ dni: '12345678', nombre: 'ANA PRUEBA', mensaje: 'Confirma tus datos.' });
    fixture.detectChanges();
    const nombre = fixture.nativeElement.querySelector('#nombre-cliente') as HTMLInputElement;
    expect(nombre.value).toBe('ANA PRUEBA');
    expect(nombre.readOnly).toBe(false);
    http.expectNone('/api/carta-publica/1/pedidos');
  });

  it('permite el ingreso manual si se agotó la cuota', () => {
    escribir('#dni-cliente', '12345678');
    http.expectOne('/api/carta-publica/csrf').flush(null);
    http.expectOne('/api/carta-publica/1/consulta-dni').flush({ dni: '12345678', nombre: null, mensaje: 'Escribe el nombre manualmente.' });
    escribir('#nombre-cliente', 'CLIENTE MANUAL');
    expect(fixture.nativeElement.querySelector('#nombre-cliente').value).toBe('CLIENTE MANUAL');
    expect(fixture.nativeElement.querySelector('button[type=submit]').disabled).toBe(false);
  });

  it('descarta el nombre automático al cambiar a otro DNI', () => {
    escribir('#dni-cliente', '12345678');
    http.expectOne('/api/carta-publica/csrf').flush(null);
    http.expectOne('/api/carta-publica/1/consulta-dni').flush({ dni: '12345678', nombre: 'ANA PRUEBA', mensaje: '' });
    escribir('#dni-cliente', '87654321');
    expect(fixture.nativeElement.querySelector('#nombre-cliente').value).toBe('');
    http.expectOne('/api/carta-publica/csrf').flush(null);
    http.expectOne('/api/carta-publica/1/consulta-dni').flush({ dni: '87654321', nombre: 'OTRO CLIENTE', mensaje: '' });
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('#nombre-cliente').value).toBe('OTRO CLIENTE');
  });

  function enviarPrimero() {
    escribir('#dni-cliente','12345678');
    http.expectOne('/api/carta-publica/csrf').flush(null);
    http.expectOne('/api/carta-publica/1/consulta-dni').flush({dni:'12345678',nombre:'CLIENTE PRUEBA',mensaje:''});
    fixture.detectChanges();fixture.nativeElement.querySelector('button[type=submit]').click();
    http.expectOne('/api/carta-publica/csrf').flush(null);
    http.expectOne('/api/carta-publica/1/pedidos').flush({idpedido:88});fixture.detectChanges();
  }

  function revisarOtro(cuenta: number|null) {
    const seguir=[...fixture.nativeElement.querySelectorAll('button')].find((b:any)=>b.textContent.includes('Seguir pidiendo')) as HTMLButtonElement;
    seguir.click();fixture.detectChanges();
    fixture.nativeElement.querySelector('.tarjeta-producto').click();fixture.detectChanges();
    fixture.nativeElement.querySelector('.acciones button').click();
    http.expectOne('/api/carta-publica/1/cuenta').flush({cuenta,clienteRegistrado:cuenta!==null});fixture.detectChanges();
  }

  it('reutiliza la cuenta del primer pedido sin pedir ni reenviar su DNI y limpia las notas',()=>{
    escribir('#notas-pedido','Sin azúcar');
    enviarPrimero();revisarOtro(88);
    expect(fixture.nativeElement.querySelector('#dni-cliente')).toBeNull();
    expect(fixture.nativeElement.querySelector('#nombre-cliente')).toBeNull();
    expect(fixture.nativeElement.querySelector('#notas-pedido').value).toBe('');
    expect(fixture.nativeElement.textContent).toContain('Este pedido se agregará a la cuenta de tu mesa.');
    fixture.nativeElement.querySelector('button[type=submit]').click();
    http.expectOne('/api/carta-publica/csrf').flush(null);
    const req=http.expectOne('/api/carta-publica/1/pedidos');
    expect(req.request.body).toMatchObject({cuenta:88,dni:'',nombre:'',productos:[{idproducto:1,cantidad:1}]});
    req.flush({idpedido:89});fixture.detectChanges();
    http.expectNone('/api/carta-publica/1/consulta-dni');
  });

  it('consulta la cuenta vigente al revisar desde otro teléfono sin mostrar datos del primer cliente',()=>{
    fixture.nativeElement.querySelector('.volver').click();fixture.detectChanges();
    fixture.nativeElement.querySelector('.acciones button').click();
    http.expectOne('/api/carta-publica/1/cuenta').flush({cuenta:55,clienteRegistrado:true});fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('#dni-cliente')).toBeNull();
    expect(fixture.nativeElement.textContent).not.toContain('12345678');
    http.expectNone('/api/carta-publica/1/consulta-dni');
  });

  it('vuelve a solicitar datos cuando la cuenta fue cobrada y liberada',()=>{
    enviarPrimero();revisarOtro(null);
    expect(fixture.nativeElement.querySelector('#dni-cliente').value).toBe('');
    expect(fixture.nativeElement.querySelector('#nombre-cliente').value).toBe('');
    fixture.nativeElement.querySelector('button[type=submit]').click();fixture.detectChanges();
    http.expectNone('/api/carta-publica/1/pedidos');
    expect(fixture.nativeElement.textContent).toContain('El DNI debe tener 8 dígitos');
  });

  it('recupera el formulario si la cuenta se cerró justo antes del envío y conserva los productos',()=>{
    enviarPrimero();revisarOtro(88);
    fixture.nativeElement.querySelector('button[type=submit]').click();
    http.expectOne('/api/carta-publica/csrf').flush(null);
    http.expectOne('/api/carta-publica/1/pedidos').flush({mensaje:'La cuenta se cerró. Revisa tus datos.'},{status:409,statusText:'Conflict'});
    http.expectOne('/api/carta-publica/1/cuenta').flush({cuenta:null,clienteRegistrado:false});fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('#dni-cliente')).not.toBeNull();
    expect(fixture.nativeElement.textContent).toContain('La cuenta se cerró');
    expect(fixture.nativeElement.textContent).toContain('Café');
  });
});
