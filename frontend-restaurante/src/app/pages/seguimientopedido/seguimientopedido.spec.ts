import { signal } from '@angular/core';
import { ActivatedRoute, Router, convertToParamMap } from '@angular/router';
import { TestBed } from '@angular/core/testing';
import { NgbModal } from '@ng-bootstrap/ng-bootstrap';
import { BehaviorSubject, of, Subject, throwError } from 'rxjs';
import { Pedido } from '../../models/Pedido';
import { Autenticacionservice } from '../../services/autenticacionservice';
import { Pedidoservice } from '../../services/pedidoservice';
import { Seguimientopedido } from './seguimientopedido';

const pendiente = { idestado: 1, nombre: 'PENDIENTE' };
const porConfirmar = { idestado: 7, nombre: 'POR_CONFIRMAR' };
const solicitud: Pedido = { idpedido: 15, fecha: '2026-11-14T00:27:00', origenPedido: 'QR', estado: porConfirmar, detalles: [], mesa: { idmesa: 1, numero: 1 } };

describe('Confirmacion QR en Seguimiento', () => {
  let esMesero: ReturnType<typeof signal<boolean>>;
  const esAdministrador = signal(false);
  const servicio = { listarpedidos: vi.fn(), listarSolicitudesQr: vi.fn(), listarestados: vi.fn(), pausados: vi.fn(), confirmarSolicitudQr: vi.fn(), consultarPedido: vi.fn(), consultarHistorial: vi.fn(), cancelarpedido: vi.fn(), confirmarEntrega: vi.fn() };
  const modal = { open: vi.fn(), dismissAll: vi.fn() };
  const parametros = new BehaviorSubject(convertToParamMap({}));
  const router = { navigate: vi.fn().mockResolvedValue(true) };

  beforeEach(() => {
    vi.clearAllMocks();
    parametros.next(convertToParamMap({}));
    esMesero = signal(true);
    esAdministrador.set(false);
    servicio.pausados.mockReturnValue(of([]));
    servicio.listarpedidos.mockReturnValue(of([{ ...solicitud, idpedido: 10, estado: pendiente, origenPedido: 'MESERO' }]));
    servicio.listarSolicitudesQr.mockReturnValue(of([solicitud]));
    servicio.listarestados.mockReturnValue(of([pendiente, porConfirmar]));
    TestBed.configureTestingModule({ imports: [Seguimientopedido], providers: [
      { provide: Pedidoservice, useValue: servicio },
      { provide: Autenticacionservice, useValue: { esMesero, esAdministrador } },
      { provide: NgbModal, useValue: modal },
      { provide: ActivatedRoute, useValue: { queryParamMap: parametros } },
      { provide: Router, useValue: router },
    ] });
  });

  it('abre directamente los pedidos QR desde el aviso y reacciona al cambiar el filtro', () => {
    parametros.next(convertToParamMap({ estado: 'POR_CONFIRMAR' }));
    const f = TestBed.createComponent(Seguimientopedido);
    expect(f.componentInstance.estadoSeleccionado()).toBe('POR_CONFIRMAR');
    expect(f.componentInstance.pedidosFiltrados().map(item => item.pedido.idpedido)).toEqual([15]);
    f.componentInstance.cambiarPestana('PAGADO');
    expect(router.navigate).toHaveBeenCalledWith([], expect.objectContaining({queryParams:{estado:'PAGADO'}}));
    parametros.next(convertToParamMap({ estado: 'POR_CONFIRMAR' }));
    expect(f.componentInstance.estadoSeleccionado()).toBe('POR_CONFIRMAR');
    expect(f.componentInstance.paginaActual()).toBe(1);
  });

  it('muestra la solicitud, permite filtrarla y ofrece confirmarla al mesero', () => {
    const f = TestBed.createComponent(Seguimientopedido);
    f.detectChanges();
    expect(f.componentInstance.pedidos()).toHaveLength(2);
    expect(f.nativeElement.textContent).toContain('Por confirmar');
    expect(f.nativeElement.querySelectorAll('.btn-confirmar-qr')).toHaveLength(1);
    f.componentInstance.cambiarPestana('POR_CONFIRMAR');
    expect(f.componentInstance.pedidosFiltrados().map(i => i.pedido.idpedido)).toEqual([15]);
  });

  it('permite al administrador confirmar aunque no tenga rol de mesero', () => {
    esMesero.set(false);
    esAdministrador.set(true);
    servicio.confirmarSolicitudQr.mockReturnValue(new Subject<void>());
    const f = TestBed.createComponent(Seguimientopedido);
    f.detectChanges();
    const button: HTMLButtonElement = f.nativeElement.querySelector('.btn-confirmar-qr');
    expect(button).not.toBeNull();
    button.click();
    expect(servicio.confirmarSolicitudQr).toHaveBeenCalledWith(15);
  });

  it('no ofrece ni ejecuta la confirmacion para otros roles', () => {
    esMesero.set(false);
    const f = TestBed.createComponent(Seguimientopedido);
    f.detectChanges();
    expect(f.nativeElement.querySelector('.btn-confirmar-qr')).toBeNull();
    f.componentInstance.confirmarSolicitudQr(solicitud);
    expect(servicio.confirmarSolicitudQr).not.toHaveBeenCalled();
  });

  it('evita confirmar dos veces mientras espera y cambia a pendiente al guardar', () => {
    const respuesta = new Subject<void>();
    servicio.confirmarSolicitudQr.mockReturnValue(respuesta);
    const f = TestBed.createComponent(Seguimientopedido);
    f.componentInstance.confirmarSolicitudQr(solicitud);
    f.componentInstance.confirmarSolicitudQr(solicitud);
    expect(servicio.confirmarSolicitudQr).toHaveBeenCalledTimes(1);
    servicio.listarSolicitudesQr.mockReturnValue(of([]));
    servicio.listarpedidos.mockReturnValue(of([{ ...solicitud, estado: pendiente }]));
    respuesta.next(); respuesta.complete();
    expect(f.componentInstance.pedidos()[0].estado?.nombre).toBe('PENDIENTE');
    expect(f.componentInstance.mensajeExito()).toContain('enviado a Cocina');
  });

  it('muestra el rechazo del servidor sin retirar la solicitud', () => {
    servicio.confirmarSolicitudQr.mockReturnValue(throwError(() => ({ error: { mensaje: 'Producto no disponible' } })));
    const f = TestBed.createComponent(Seguimientopedido);
    f.componentInstance.confirmarSolicitudQr(solicitud);
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('Producto no disponible');
    expect(f.componentInstance.pedidos().some(p => p.idpedido === 15)).toBe(true);
  });

  it('abre el detalle QR sin consultar endpoints que excluyen solicitudes sin confirmar', () => {
    modal.open.mockReturnValue({ hidden: new Subject<void>() });
    const f = TestBed.createComponent(Seguimientopedido);
    f.detectChanges();
    const button: HTMLButtonElement = f.nativeElement.querySelector('tbody .btn-ver-pedido:not(.btn-confirmar-qr):not(.btn-cancelar-qr)');
    button.click();
    expect(modal.open).toHaveBeenCalled();
    expect(f.componentInstance.pedidoSeleccionado()?.idpedido).toBe(15);
    expect(servicio.consultarPedido).not.toHaveBeenCalled();
    expect(servicio.consultarHistorial).not.toHaveBeenCalled();
  });
  it.each(['MESERO', 'ADMINISTRADOR'])('permite cancelar una solicitud QR como %s y conserva el pedido cancelado', (rol) => {
    esMesero.set(rol === 'MESERO');
    esAdministrador.set(rol === 'ADMINISTRADOR');
    modal.open.mockReturnValue({ result: new Promise(() => {}), hidden: new Subject<void>() });
    servicio.cancelarpedido.mockReturnValue(of({ id: 1, idpedido: 15, estado: 'CANCELADA' }));
    const f = TestBed.createComponent(Seguimientopedido);
    f.detectChanges();
    const button: HTMLButtonElement = f.nativeElement.querySelector('.btn-cancelar-qr');
    expect(button).not.toBeNull();
    button.click();
    expect(servicio.cancelarpedido).not.toHaveBeenCalled();
    f.componentInstance.motivoCancelacion.set('Cliente se retiró por demora');
    f.componentInstance.confirmarCancelacion();
    expect(servicio.cancelarpedido).toHaveBeenCalledWith(15, 'Cliente se retiró por demora', null);
    expect(f.componentInstance.mensajeExito()).toContain('cancelado');
    expect(f.componentInstance.mostrarCancelaciones()).toBe(true);
  });

  it.each(['MESERO', 'ADMINISTRADOR'])('permite cancelar pendientes de cualquier origen como %s', (rol) => {
    esMesero.set(rol === 'MESERO');
    esAdministrador.set(rol === 'ADMINISTRADOR');
    const f = TestBed.createComponent(Seguimientopedido);
    for (const origenPedido of ['QR', 'MESERO'] as const) {
      expect(f.componentInstance.puedeCancelar({ ...solicitud, origenPedido, estado: pendiente })).toBe(true);
    }
    f.detectChanges();
    expect(f.nativeElement.textContent).toContain('Cancelar pedido');
  });

  it.each(['MESERO', 'ADMINISTRADOR'])('permite solicitar cancelacion desde preparacion y bloquea cancelados para %s', (rol) => {
    esMesero.set(rol === 'MESERO');
    esAdministrador.set(rol === 'ADMINISTRADOR');
    const f = TestBed.createComponent(Seguimientopedido);
    for (const nombre of ['EN_PREPARACION', 'LISTO', 'EN_CAMINO', 'ENTREGADO']) {
      expect(f.componentInstance.puedeCancelar({ ...solicitud, estado: { idestado: 2, nombre } })).toBe(true);
    }
  });

  it.each(['MESERO','ADMINISTRADOR'])('oculta y bloquea cancelar pagados para %s',rol=>{
    esMesero.set(rol==='MESERO');esAdministrador.set(rol==='ADMINISTRADOR');
    const pagado={...solicitud,estado:{idestado:5,nombre:'PAGADO'}};
    servicio.listarpedidos.mockReturnValue(of([pagado]));servicio.listarSolicitudesQr.mockReturnValue(of([]));
    servicio.listarestados.mockReturnValue(of([pagado.estado]));
    const f=TestBed.createComponent(Seguimientopedido);f.detectChanges();
    expect(f.nativeElement.querySelector('.btn-cancelar-qr')).toBeNull();
    expect(f.componentInstance.puedeCancelar(pagado)).toBe(false);
    f.componentInstance.pedidoACancelar.set(pagado);f.componentInstance.motivoCancelacion.set('Intento desde modal antiguo');
    f.componentInstance.confirmarCancelacion();expect(servicio.cancelarpedido).not.toHaveBeenCalled();
  });

  it('conserva la solicitud y muestra el rechazo si falla la cancelacion', () => {
    modal.open.mockReturnValue({ result: new Promise(() => {}), hidden: new Subject<void>() });
    servicio.cancelarpedido.mockReturnValue(throwError(() => ({ error: { mensaje: 'La solicitud ya fue confirmada' } })));
    const f = TestBed.createComponent(Seguimientopedido);
    f.detectChanges();
    f.nativeElement.querySelector('.btn-cancelar-qr').click();
    f.componentInstance.motivoCancelacion.set('Cliente se retiró por demora');
    f.componentInstance.confirmarCancelacion();
    expect(f.componentInstance.errorCancelacion()).toBe('La solicitud ya fue confirmada');
    expect(f.componentInstance.pedidos().some(p => p.idpedido === 15)).toBe(true);
  });

  it.each(['MESERO', 'ADMINISTRADOR'])('ofrece confirmar entrega únicamente de pedidos en camino como %s', rol => {
    esMesero.set(rol === 'MESERO'); esAdministrador.set(rol === 'ADMINISTRADOR');
    const enCamino = { ...solicitud, estado: { idestado: 8, nombre: 'EN_CAMINO' } };
    servicio.listarpedidos.mockReturnValue(of([enCamino]));
    servicio.listarSolicitudesQr.mockReturnValue(of([]));
    servicio.listarestados.mockReturnValue(of([enCamino.estado]));
    const f = TestBed.createComponent(Seguimientopedido); f.detectChanges();
    expect(f.nativeElement.querySelector('.btn-entregar')?.textContent).toContain('Confirmar entrega');
    for (const nombre of ['LISTO', 'ENTREGADO', 'CANCELADO', 'PAGADO']) {
      expect(f.componentInstance.puedeEntregar({ ...enCamino, estado: { idestado: 4, nombre } })).toBe(false);
    }
  });

  it('evita doble confirmación y refleja entrega para cobranza', () => {
    const enCamino = { ...solicitud, estado: { idestado: 8, nombre: 'EN_CAMINO' } };
    const entregado = { ...enCamino, estado: { idestado: 4, nombre: 'ENTREGADO' } };
    servicio.listarpedidos.mockReturnValue(of([enCamino])); servicio.listarSolicitudesQr.mockReturnValue(of([]));
    const respuesta = new Subject<Pedido>(); servicio.confirmarEntrega.mockReturnValue(respuesta);
    const f = TestBed.createComponent(Seguimientopedido);
    f.componentInstance.confirmarEntrega(enCamino); f.componentInstance.confirmarEntrega(enCamino);
    expect(servicio.confirmarEntrega).toHaveBeenCalledTimes(1);
    servicio.listarpedidos.mockReturnValue(of([entregado]));
    respuesta.next(entregado); respuesta.complete();
    expect(f.componentInstance.pedidos()[0].estado?.nombre).toBe('ENTREGADO');
    expect(f.componentInstance.mensajeExito()).toContain('disponible para cobrar');
    expect(f.componentInstance.entregando()).toBeNull();
  });

  it('otros roles no ofrecen ni ejecutan entrega y un error conserva el pedido', () => {
    const enCamino = { ...solicitud, estado: { idestado: 8, nombre: 'EN_CAMINO' } };
    servicio.listarpedidos.mockReturnValue(of([enCamino])); servicio.listarSolicitudesQr.mockReturnValue(of([]));
    esMesero.set(false);
    const f = TestBed.createComponent(Seguimientopedido); f.detectChanges();
    expect(f.nativeElement.querySelector('.btn-entregar')).toBeNull();
    f.componentInstance.confirmarEntrega(enCamino);
    expect(servicio.confirmarEntrega).not.toHaveBeenCalled();
    esMesero.set(true);
    servicio.confirmarEntrega.mockReturnValue(throwError(() => ({ error: { mensaje: 'La entrega ya cambió' } })));
    f.componentInstance.confirmarEntrega(enCamino); f.detectChanges();
    expect(f.componentInstance.errorEntrega()).toBe('La entrega ya cambió');
    expect(f.componentInstance.pedidos()[0].estado?.nombre).toBe('EN_CAMINO');
  });

});
