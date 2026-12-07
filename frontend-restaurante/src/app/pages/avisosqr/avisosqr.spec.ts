import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { appsettings } from '../../configuracion/appsettings';
import { Pedido } from '../../models/Pedido';
import { Autenticacionservice } from '../../services/autenticacionservice';
import { Avisosqr } from './avisosqr';

const solicitud = (idpedido:number, mesa=3):Pedido => ({ idpedido,fecha:'2026-11-18T02:00:00',origenPedido:'QR',
  estado:{idestado:7,nombre:'POR_CONFIRMAR'},mesa:{idmesa:mesa,numero:mesa},detalles:[] });

describe('Avisos globales de pedidos QR', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<Avisosqr>;
  let autenticacion: Autenticacionservice;
  const url=appsettings.apiurl+'pedidos/por-confirmar';

  beforeEach(() => {
    vi.useFakeTimers();
    TestBed.configureTestingModule({imports:[Avisosqr],providers:[provideHttpClient(),provideHttpClientTesting(),
      provideRouter([{path:'pedidos',data:{opcion:true},children:[]},{path:'seguimiento',data:{opcion:true},children:[]}]),
    ]});
    http=TestBed.inject(HttpTestingController);autenticacion=TestBed.inject(Autenticacionservice);
  });
  afterEach(() => {
    fixture?.destroy();
    try { http.verify({ignoreCancelled:true}); } finally { vi.useRealTimers(); }
  });

  function sesion(roles:string[], endpoints=['/pedidos','/seguimiento'], idusuario=1) {
    autenticacion.consultarSesion().subscribe();
    http.expectOne(appsettings.apiurl+'auth/sesion').flush({idusuario,nombre:'Personal',login:'personal',roles,
      opciones:endpoints.map((endpoint,i)=>({idopcion:i+1,nombre:endpoint,endpoint,orden:i+1})),
    });
  }
  function iniciar() {
    fixture=TestBed.createComponent(Avisosqr);fixture.detectChanges();vi.advanceTimersByTime(1);
  }
  function recibir(pedidos:Pedido[]) {
    http.expectOne(url).flush(pedidos);fixture.detectChanges();
  }
  function siguiente() { vi.advanceTimersByTime(10000); }

  it.each(['MESERO','ADMINISTRADOR'])('avisa al %s e incluye mesa, contador y enlace al filtro', rol => {
    sesion([rol]);iniciar();recibir([solicitud(1)]);
    expect(fixture.nativeElement.textContent).toContain('Nuevo pedido QR');
    expect(fixture.nativeElement.textContent).toContain('Mesa 3');
    expect(fixture.nativeElement.querySelector('.contador-qr strong').textContent).toBe('1');
    expect(fixture.nativeElement.querySelector('.ver-pedido').getAttribute('href')).toBe('/seguimiento?estado=POR_CONFIRMAR');
  });

  it.each([{roles:[]},{roles:['COCINERO']},{roles:['CAJERO']}])('no consulta ni muestra avisos con roles $roles', ({roles}) => {
    sesion(roles);iniciar();siguiente();
    http.expectNone(url);expect(fixture.nativeElement.querySelector('.avisos-qr')).toBeNull();
  });

  it('no consulta sin sesión o sin las opciones necesarias', () => {
    iniciar();http.expectNone(url);
    sesion(['MESERO'],['/seguimiento']);fixture.detectChanges();vi.advanceTimersByTime(1);
    http.expectNone(url);expect(fixture.nativeElement.querySelector('.avisos-qr')).toBeNull();
  });

  it('no repite el aviso del mismo pedido después de cerrarlo', () => {
    sesion(['MESERO']);iniciar();recibir([solicitud(1)]);
    fixture.nativeElement.querySelector('.cerrar-aviso').click();fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.aviso-qr')).toBeNull();
    siguiente();recibir([solicitud(1)]);
    expect(fixture.nativeElement.querySelector('.aviso-qr')).toBeNull();
    expect(fixture.nativeElement.querySelector('.contador-qr strong').textContent).toBe('1');
  });

  it('cierra automáticamente el aviso y conserva el contador de pendientes', () => {
    sesion(['MESERO']);iniciar();recibir([solicitud(1)]);siguiente();recibir([solicitud(1)]);
    expect(fixture.nativeElement.querySelector('.aviso-qr')).toBeNull();
    expect(fixture.nativeElement.querySelector('.contador-qr strong').textContent).toBe('1');
  });

  it('solo anuncia los nuevos pedidos y cuenta todos los pendientes', () => {
    sesion(['MESERO']);iniciar();recibir([solicitud(1)]);
    siguiente();recibir([solicitud(1),solicitud(2,4),solicitud(3,5)]);
    const texto=fixture.nativeElement.querySelector('.aviso-qr').textContent;
    expect(texto).toContain('2 nuevos pedidos QR');expect(texto).toContain('Mesas 4, 5');
    expect(fixture.nativeElement.querySelector('.contador-qr strong').textContent).toBe('3');
  });

  it('descarta duplicados y pedidos que ya no están por confirmar', () => {
    sesion(['MESERO']);iniciar();recibir([solicitud(1),solicitud(1),{...solicitud(2),estado:{idestado:1,nombre:'PENDIENTE'}}]);
    expect(fixture.nativeElement.querySelector('.contador-qr strong').textContent).toBe('1');
    siguiente();recibir([]);
    expect(fixture.nativeElement.querySelector('.contador-qr strong').textContent).toBe('0');
    expect(fixture.nativeElement.querySelector('.aviso-qr')).toBeNull();
  });

  it('muestra la falta de conexión y se recupera sin repetir avisos anteriores', () => {
    sesion(['MESERO']);iniciar();recibir([solicitud(1)]);siguiente();
    http.expectOne(url).flush({}, {status:503,statusText:'No disponible'});fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.sin-conexion')).not.toBeNull();
    expect(fixture.nativeElement.querySelector('.contador-qr strong').textContent).toBe('—');
    siguiente();recibir([solicitud(1)]);
    expect(fixture.nativeElement.querySelector('.sin-conexion')).toBeNull();
    expect(fixture.nativeElement.querySelector('.aviso-qr')).toBeNull();
  });

  it('no superpone consultas cuando una respuesta tarda', () => {
    sesion(['MESERO']);iniciar();const primera=http.expectOne(url);siguiente();http.expectNone(url);
    primera.flush([solicitud(1)]);fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Mesa 3');
  });

  it('detiene las consultas y borra avisos al perder la sesión', () => {
    sesion(['MESERO']);iniciar();recibir([solicitud(1)]);
    autenticacion.consultarSesion().subscribe({error:()=>{}});
    http.expectOne(appsettings.apiurl+'auth/sesion').flush({}, {status:401,statusText:'Sin sesión'});
    fixture.detectChanges();siguiente();http.expectNone(url);
    expect(fixture.nativeElement.querySelector('.avisos-qr')).toBeNull();
  });

  it('no repite avisos cuando se refresca la misma sesión al navegar', () => {
    sesion(['MESERO']);iniciar();recibir([solicitud(1)]);
    fixture.nativeElement.querySelector('.cerrar-aviso').click();
    sesion(['MESERO']);fixture.detectChanges();vi.advanceTimersByTime(1);http.expectNone(url);
    siguiente();recibir([solicitud(1)]);
    expect(fixture.nativeElement.querySelector('.aviso-qr')).toBeNull();
  });

  it('restablece los avisos al cambiar de usuario y cancela solicitudes al destruirse', () => {
    sesion(['MESERO']);iniciar();recibir([solicitud(1)]);
    sesion(['ADMINISTRADOR'],['/pedidos','/seguimiento'],2);fixture.detectChanges();vi.advanceTimersByTime(1);
    recibir([solicitud(1)]);expect(fixture.nativeElement.querySelector('.aviso-qr')).not.toBeNull();
    siguiente();const consulta=http.expectOne(url);fixture.destroy();
    expect(consulta.cancelled).toBe(true);siguiente();http.expectNone(url);
  });
});
