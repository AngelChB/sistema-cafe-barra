import { TestBed, ComponentFixture } from '@angular/core/testing';
import { of, Subject, throwError } from 'rxjs';
import { Pagoizipay } from './pagoizipay';
import { Izipayservice, EstadoIzipay, SesionIzipay } from '../../services/izipayservice';

describe('Pago Izipay desde Caja y QR', () => {
  let fixture: ComponentFixture<Pagoizipay>;
  let callback: (datos: unknown) => void;
  const estado: EstadoIzipay = {disponible:true,sandbox:true,idpedido:10,total:25,estado:'ENTREGADO',pago:null};
  const sesion: SesionIzipay = {intento:'intento',authorization:'sesion',keyRSA:'public-rsa',sdkUrl:'https://sandbox-checkout.izipay.pe/payments/v1/js/index.js',config:{}};
  const servicio = {url:vi.fn((p:number,m?:number)=>m==null?`interno/${p}`:`publico/${m}/${p}`),
    estado:vi.fn(),iniciar:vi.fn(),resultado:vi.fn(),verificar:vi.fn(),cargarSdk:vi.fn(),abrir:vi.fn()};
  beforeEach(() => {
    vi.useFakeTimers(); vi.clearAllMocks();
    servicio.estado.mockReturnValue(of(estado));servicio.iniciar.mockReturnValue(of(sesion));
    servicio.cargarSdk.mockResolvedValue(undefined);
    servicio.abrir.mockImplementation((_s,_b,c)=>callback=c);
    TestBed.configureTestingModule({imports:[Pagoizipay],providers:[{provide:Izipayservice,useValue:servicio}]});
  });
  afterEach(()=>{fixture?.destroy();vi.useRealTimers();});
  function crear(mesa?:number) {
    fixture=TestBed.createComponent(Pagoizipay);fixture.componentRef.setInput('idpedido',10);
    if(mesa!=null)fixture.componentRef.setInput('mesa',mesa);
    fixture.detectChanges();vi.advanceTimersByTime(1);fixture.detectChanges();return fixture.componentInstance;
  }
  function titular(p:Pagoizipay) {
    p.formulario.setValue({firstName:'Persona',lastName:'Prueba',email:'prueba@example.test',phoneNumber:'999999999',
      document:'12345678',street:'Direccion de prueba',city:'Lima',state:'Lima',postalCode:'15000'});
  }
  it('usa el mismo componente en Caja y la ruta pública para la mesa',()=>{
    crear(2);expect(servicio.estado).toHaveBeenCalledWith('publico/2/10');
    expect(fixture.nativeElement.textContent).toContain('Modo de pruebas');
  });
  it('sin credenciales no abre un formulario ni simula aprobación',()=>{
    servicio.estado.mockReturnValue(of({...estado,disponible:false}));const p=crear();p.pagar();
    expect(fixture.nativeElement.textContent).toContain('todavía no está habilitado');
    expect(servicio.iniciar).not.toHaveBeenCalled();expect(servicio.cargarSdk).not.toHaveBeenCalled();
  });
  it('impide pagar pedidos todavía no entregados y exige datos válidos',()=>{
    servicio.estado.mockReturnValue(of({...estado,estado:'EN_CAMINO'}));const p=crear();titular(p);p.pagar();
    expect(servicio.iniciar).not.toHaveBeenCalled();p.estado.set(estado);p.formulario.controls.email.setValue('incorrecto');p.pagar();
    expect(servicio.iniciar).not.toHaveBeenCalled();
  });
  it('abre el SDK una sola vez y no registra éxito a partir de un callback sin firma',async()=>{
    const p=crear();titular(p);p.pagar();p.pagar();await vi.advanceTimersByTimeAsync(0);
    expect(servicio.iniciar).toHaveBeenCalledExactlyOnceWith('interno/10',25);
    expect(servicio.abrir).toHaveBeenCalledTimes(1);expect(p.pendiente()).toBe(true);
    callback({code:'00'});expect(servicio.resultado).not.toHaveBeenCalled();expect(p.error()).toContain('sin una confirmación verificable');
  });
  it('solo anuncia el pago después de la validación del backend',async()=>{
    const p=crear();titular(p);const emit=vi.fn();p.confirmado.subscribe(emit);
    p.pagar();await vi.advanceTimersByTimeAsync(0);
    servicio.resultado.mockReturnValue(of({...estado,estado:'APROBADO',pago:{idpago:90,idpedido:10,metodo:'IZIPAY',monto:25,vuelto:0}}));
    callback({code:'00',payloadHttp:'firmado',signature:'firma',transactionId:'transaccion'});
    expect(servicio.resultado).toHaveBeenCalledWith('interno/10',{payloadHttp:'firmado',signature:'firma',transactionId:'transaccion'});
    expect(emit).toHaveBeenCalledTimes(1);fixture.detectChanges();expect(fixture.nativeElement.textContent).toContain('ya está pagado');
  });
  it('recupera un pago pendiente al reabrir la página sin crear otro intento',()=>{
    servicio.estado.mockReturnValue(of({...estado,estado:'PENDIENTE'}));const p=crear();p.pagar();
    expect(fixture.nativeElement.textContent).toContain('Comprobar pago');expect(servicio.iniciar).not.toHaveBeenCalled();
    servicio.verificar.mockReturnValue(throwError(()=>({status:502})));p.verificar();
    expect(p.error()).toContain('antes de pagar otra vez');expect(p.pendiente()).toBe(true);
  });
  it('un rechazo firmado permite un nuevo intento sin marcar el pedido como pagado',async()=>{
    const p=crear();titular(p);p.pagar();await vi.advanceTimersByTimeAsync(0);
    servicio.resultado.mockReturnValue(of({...estado,estado:'RECHAZADO'}));callback({payloadHttp:'declinado',signature:'firma'});
    expect(p.puedePagar()).toBe(true);fixture.detectChanges();expect(fixture.nativeElement.textContent).toContain('no aprobó');
  });
  it('la demo abre Izipay sin formulario previo ni datos personales del cliente',async()=>{
    servicio.estado.mockReturnValue(of({...estado,demo:true}));const p=crear();
    expect(fixture.nativeElement.querySelector('form')).toBeNull();
    p.pagar();await vi.advanceTimersByTimeAsync(0);
    expect(servicio.iniciar).toHaveBeenCalledExactlyOnceWith('interno/10',25);
    expect(servicio.abrir).toHaveBeenCalledWith(sesion,{},expect.any(Function));
  });
  it('reutiliza DNI y telefono sin sobrescribir las correcciones del titular',()=>{
    servicio.estado.mockReturnValue(of({...estado,demo:false,facturacion:{document:'12345678',phoneNumber:'999999999'}}));
    const p=crear();expect(p.formulario.controls.document.value).toBe('12345678');
    expect(fixture.nativeElement.querySelector('input[formControlName="document"]')).toBeNull();
    p.reutilizados.set([]);fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('input[formControlName="document"]')).not.toBeNull();
    p.formulario.controls.document.setValue('87654321');p.formulario.controls.document.markAsDirty();
    vi.advanceTimersByTime(5000);expect(p.formulario.controls.document.value).toBe('87654321');
  });

  it('consulta automáticamente la demo al finalizar aunque el callback no tenga firma',async()=>{
    servicio.estado.mockReturnValue(of({...estado,demo:true}));
    servicio.verificar.mockReturnValue(of({...estado,demo:true,estado:'APROBADO',pago:{idpago:90,idpedido:10,metodo:'IZIPAY',monto:25,vuelto:0}}));
    const p=crear();const emit=vi.fn();p.confirmado.subscribe(emit);p.pagar();await vi.advanceTimersByTimeAsync(0);
    callback({code:'00'});
    expect(servicio.verificar).toHaveBeenCalledExactlyOnceWith('interno/10');expect(emit).toHaveBeenCalledOnce();
    expect(servicio.resultado).not.toHaveBeenCalled();
  });

  it('mixto calcula saldo y vuelto y exige confirmar efectivo antes de iniciar',async()=>{
    servicio.estado.mockReturnValue(of({...estado,demo:true}));const p=crear();
    fixture.componentRef.setInput('mixto',true);fixture.detectChanges();vi.advanceTimersByTime(1);
    p.efectivo.set('10,00');p.recibido.set('20');p.pagar();
    expect(servicio.iniciar).not.toHaveBeenCalled();expect(p.reparto()?.izipay).toBe(15);expect(p.reparto()?.vuelto).toBe(10);
    p.efectivoConfirmado.set(true);p.pagar();await vi.advanceTimersByTimeAsync(0);
    expect(servicio.iniciar).toHaveBeenCalledExactlyOnceWith('interno/10',25,{efectivo:10,recibido:20,efectivoConfirmado:true});
  });
  it('mixto no admite total en efectivo, importe negativo ni efectivo insuficiente',()=>{
    const p=crear();fixture.componentRef.setInput('mixto',true);fixture.detectChanges();vi.advanceTimersByTime(1);
    for(const [efectivo,recibido] of [['25','25'],['-1','20'],['10','9'],['1.001','20']]){
      p.efectivo.set(efectivo);p.recibido.set(recibido);p.efectivoConfirmado.set(true);p.pagar();expect(p.reparto()).toBeNull();
    }expect(servicio.iniciar).not.toHaveBeenCalled();
  });

  it('recupera el reparto al reabrir un intento mixto y exige volver a confirmar el efectivo',()=>{
    servicio.estado.mockReturnValue(of({...estado,demo:true,estado:'RECHAZADO',efectivo:10,montoIzipay:15,vuelto:10}));
    const p=crear();fixture.componentRef.setInput('mixto',true);fixture.detectChanges();vi.advanceTimersByTime(1);
    expect(p.efectivo()).toBe('10');expect(p.recibido()).toBe('20');expect(p.mixtoValido()).toBe(false);
    p.pagar();expect(servicio.iniciar).not.toHaveBeenCalled();
  });

});
