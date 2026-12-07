import { TestBed } from '@angular/core/testing';
import { of, Subject, throwError } from 'rxjs';
import { PagoCobranzaConfirmado, PedidoCobranza } from '../../models/PedidoCobranza';
import { Cobranzaservice } from '../../services/cobranzaservice';
import { Principalcobranza } from './principalcobranza';

const pedido: PedidoCobranza = {
  idpedido: 12,
  fecha: '2026-11-12T08:56:00',
  cliente: 'Lucía Ramírez',
  mesa: 1,
  origenPedido: 'MESERO',
  total: 24,
};

describe('Principalcobranza', () => {
  const listarPendientes = vi.fn();
  const listarPagados = vi.fn();
  const consultarPendiente = vi.fn();
  const registrarPago = vi.fn();
  const consultarComprobante = vi.fn();

  beforeEach(() => {
    listarPendientes.mockReset().mockReturnValue(of([pedido, {
      ...pedido, idpedido: 13, cliente: 'Carlos', mesa: 2,
    }]));
    listarPagados.mockReset();
    consultarPendiente.mockReset();
    registrarPago.mockReset();
    consultarComprobante.mockReset();

    TestBed.configureTestingModule({
      imports: [Principalcobranza],
      providers: [{ provide: Cobranzaservice, useValue: { listarPendientes, listarPagados, consultarPendiente, registrarPago, consultarComprobante } }],
    });
  });

  it('busca por cliente sin tildes y muestra el detalle con el importe del servidor', async () => {
    consultarPendiente.mockReturnValue(of({
      pedido,
      lineas: [{
        iddetalle: 1, producto: 'Latte', urlimg: '/assets/productos/latte.jpg', cantidad: 2, precioUnitario: 12,
        subtotal: 24, observacion: null,
      }],
    }));

    const fixture = TestBed.createComponent(Principalcobranza);
    await fixture.whenStable();
    const raiz = fixture.nativeElement as HTMLElement;
    const buscador = raiz.querySelector<HTMLInputElement>('input[type="search"]')!;
    buscador.value = 'lucia';
    buscador.dispatchEvent(new Event('input'));
    await fixture.whenStable();

    expect(raiz.querySelectorAll('tbody tr')).toHaveLength(1);
    raiz.querySelector<HTMLButtonElement>('tbody button')!.click();
    await fixture.whenStable();
    expect(consultarPendiente).toHaveBeenCalledWith(12);
    expect(raiz.textContent).toContain('Detalle del pedido #P00012');
    expect(raiz.textContent).toContain('Latte');
    expect(raiz.querySelector('.imagen-producto img')?.getAttribute('src')).toBe('/assets/productos/latte.jpg');
    expect(raiz.textContent).toContain('24.00');
  });

  it('retira un pedido cuando el servidor informa que ya no es cobrable', async () => {
    consultarPendiente.mockReturnValue(throwError(() => ({ status: 404 })));

    const fixture = TestBed.createComponent(Principalcobranza);
    await fixture.whenStable();
    const raiz = fixture.nativeElement as HTMLElement;
    raiz.querySelector<HTMLButtonElement>('tbody button')!.click();
    await fixture.whenStable();
    expect(raiz.textContent).toContain('Ese pedido ya no está pendiente de cobro.');
    expect(raiz.textContent).not.toContain('#P00012');
    expect(raiz.textContent).toContain('#P00013');
  });
  it('calcula el vuelto en efectivo y confirma solo después de guardar', async () => {
    consultarPendiente.mockReturnValue(of({ pedido, lineas: [] }));
    const confirmacion = new Subject<PagoCobranzaConfirmado>();
    registrarPago.mockReturnValue(confirmacion);

    const fixture = TestBed.createComponent(Principalcobranza);
    await fixture.whenStable();
    const raiz = fixture.nativeElement as HTMLElement;
    raiz.querySelector<HTMLButtonElement>('tbody button')!.click();
    await fixture.whenStable();

    const monto = raiz.querySelector<HTMLInputElement>('#monto-recibido')!;
    const boton = raiz.querySelector<HTMLButtonElement>('button[type="submit"]')!;
    monto.value = '23,99';
    monto.dispatchEvent(new Event('input'));
    await fixture.whenStable();
    expect(boton.disabled).toBe(true);

    monto.value = '30,00';
    monto.dispatchEvent(new Event('input'));
    await fixture.whenStable();
    expect(raiz.querySelector('output')?.textContent).toContain('6.00');
    boton.click();
    await fixture.whenStable();
    expect(registrarPago).toHaveBeenCalledWith(12, {
      metodo: 'EFECTIVO', totalEsperado: 24, montoRecibido: 30,
    });
    expect(boton.disabled).toBe(true);
    expect(raiz.textContent).not.toContain('¡Pago registrado correctamente!');

    confirmacion.next({ idpago: 9, idpedido: 12, metodo: 'EFECTIVO', monto: 24, vuelto: 6 });
    confirmacion.complete();
    await fixture.whenStable();
    expect(raiz.textContent).toContain('¡Pago registrado correctamente!');
  });

  it('ofrece efectivo, Izipay y mixto sin duplicar pagos manuales', async () => {
    consultarPendiente.mockReturnValue(of({pedido,lineas:[]}));
    const fixture=TestBed.createComponent(Principalcobranza);
    await fixture.whenStable();const raiz=fixture.nativeElement as HTMLElement;
    raiz.querySelector<HTMLButtonElement>('tbody button')!.click();await fixture.whenStable();
    expect(Array.from(raiz.querySelectorAll<HTMLInputElement>('input[name="metodoPago"]')).map(i=>i.value)).toEqual(['EFECTIVO','IZIPAY','MIXTO']);
    expect(registrarPago).not.toHaveBeenCalled();
  });
  it('abre el comprobante del pago confirmado y permite imprimirlo', async () => {
    consultarPendiente.mockReturnValue(of({ pedido, lineas: [] }));
    registrarPago.mockReturnValue(of({ idpago: 9, idpedido: 12, metodo: 'EFECTIVO', monto: 24, vuelto: 0 }));
    consultarComprobante.mockReturnValue(of({
      idpago: 9, fechaPago: '2026-11-12T10:30:00', metodoPago: 'EFECTIVO', totalPagado: 24,
      detalle: { pedido, lineas: [] },
    }));
    const imprimir = vi.spyOn(window, 'print').mockImplementation(() => undefined);

    try {
      const fixture = TestBed.createComponent(Principalcobranza);
      await fixture.whenStable();
      const raiz = fixture.nativeElement as HTMLElement;
      raiz.querySelector<HTMLButtonElement>('tbody button')!.click();
      await fixture.whenStable();
      expect(raiz.querySelector('.panel-pago button.boton-secundario')).toBeNull();

      const monto=raiz.querySelector<HTMLInputElement>('#monto-recibido')!;
      monto.value='24';monto.dispatchEvent(new Event('input'));
      await fixture.whenStable();
      raiz.querySelector<HTMLButtonElement>('button[type="submit"]')!.click();
      await fixture.whenStable();

      const dialogo = raiz.querySelector('dialog')!;
      dialogo.showModal = () => dialogo.setAttribute('open', '');
      raiz.querySelector<HTMLButtonElement>('.panel-pago button.boton-secundario')!.click();
      await fixture.whenStable();

      expect(consultarComprobante).toHaveBeenCalledWith(12, 9);
      expect(dialogo.open).toBe(true);
      expect(dialogo.textContent).toContain('Comprobante interno de pago');
      expect(dialogo.textContent).toContain('Efectivo');
      dialogo.querySelector<HTMLButtonElement>('button.boton-primario')!.click();
      expect(imprimir).toHaveBeenCalledOnce();
    } finally {
      imprimir.mockRestore();
    }
  });
  it('busca un pedido pagado y reabre su comprobante desde la lista', async () => {
    const pago = {
      idpago: 9, idpedido: 12, fechaPago: '2026-11-12T10:30:00',
      cliente: pedido.cliente, mesa: pedido.mesa, metodoPago: 'YAPE_PLIN', totalPagado: 24,
    };
    listarPagados.mockReturnValue(of([pago, { ...pago, idpago: 10, idpedido: 13 }]));
    consultarComprobante.mockReturnValue(of({
      ...pago, detalle: { pedido, lineas: [] },
    }));

    const fixture = TestBed.createComponent(Principalcobranza);
    await fixture.whenStable();
    const raiz = fixture.nativeElement as HTMLElement;
    raiz.querySelectorAll<HTMLButtonElement>('.vistas-cobranza button')[1].click();
    await fixture.whenStable();

    const buscador = raiz.querySelector<HTMLInputElement>('input[type="search"]')!;
    buscador.value = '#P00012';
    buscador.dispatchEvent(new Event('input'));
    await fixture.whenStable();
    const tabla = raiz.querySelector('table[aria-label="Pedidos pagados"]')!;
    expect(tabla.querySelectorAll('tbody tr')).toHaveLength(1);
    expect(tabla.textContent).toContain('Yape/Plin');

    const dialogo = raiz.querySelector('dialog')!;
    dialogo.showModal = () => dialogo.setAttribute('open', '');
    tabla.querySelector<HTMLButtonElement>('tbody button')!.click();
    await fixture.whenStable();

    expect(consultarComprobante).toHaveBeenCalledWith(12, 9);
    expect(dialogo.open).toBe(true);
    expect(dialogo.textContent).toContain('Comprobante interno de pago');
  });
});
