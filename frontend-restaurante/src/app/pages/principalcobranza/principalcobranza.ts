import { Caja } from '../caja/caja';
import { Estadisticas } from '../estadisticas/estadisticas';
import { Pagoizipay } from '../pagoizipay/pagoizipay';
import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, ElementRef, OnInit, computed, inject, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { finalize } from 'rxjs';
import {
  ComprobanteInterno, DetalleCobranza, MetodoCobranza, PagoCobranzaConfirmado,
  PagoResumenCobranza, PedidoCobranza, RegistroPagoCobranza,
} from '../../models/PedidoCobranza';
import { Cobranzaservice } from '../../services/cobranzaservice';

const MONEDA = new Intl.NumberFormat('es-PE', { style: 'currency', currency: 'PEN' });
const FECHA = new Intl.DateTimeFormat('es-PE', {
  day: '2-digit',
  month: 'short',
  hour: '2-digit',
  minute: '2-digit',
  hourCycle: 'h23',
});

@Component({
  selector: 'app-principalcobranza',
  imports: [DatePipe, Pagoizipay, Caja, Estadisticas],
  templateUrl: './principalcobranza.html',
  styleUrl: './principalcobranza.css',
})
export class Principalcobranza implements OnInit {
  protected readonly seccion = signal<'cobros'|'caja'|'estadisticas'>('cobros');
  private readonly servicio = inject(Cobranzaservice);
  private readonly destroyRef = inject(DestroyRef);
  private readonly pedidos = signal<PedidoCobranza[]>([]);

  private readonly pagados = signal<PagoResumenCobranza[]>([]);
  protected readonly vista = signal<'pendientes' | 'pagados'>('pendientes');

  protected readonly busqueda = signal('');
  protected readonly detalle = signal<DetalleCobranza | null>(null);
  protected readonly cargando = signal(false);
  protected readonly detalleEnCarga = signal<number | null>(null);
  protected readonly errorLista = signal('');
  protected readonly errorDetalle = signal('');
  protected readonly errorPago = signal('');
  protected readonly metodo = signal<MetodoCobranza>('EFECTIVO');
  protected readonly recibido = signal('');
  protected readonly registrandoPago = signal(false);
  protected readonly pago = signal<PagoCobranzaConfirmado | null>(null);
  protected readonly comprobante = signal<ComprobanteInterno | null>(null);
  protected readonly cargandoComprobante = signal(false);
  protected readonly errorComprobante = signal('');
  private readonly dialogoComprobante = viewChild.required<ElementRef<HTMLDialogElement>>('dialogoComprobante');
  private origenComprobante: HTMLElement | null = null;

  protected readonly metodos: ReadonlyArray<{ valor: MetodoCobranza; etiqueta: string }> = [
    { valor: 'EFECTIVO', etiqueta: 'Efectivo' },
    { valor: 'IZIPAY', etiqueta: 'Izipay · Tarjeta, QR y Yape' },
    { valor: 'MIXTO', etiqueta: 'Mixto · Efectivo + Izipay' },
  ];

  private readonly recibidoEnCentimos = computed(() => {
    const valor = this.recibido().trim();
    if (!/^[0-9]+(?:[.,][0-9]{1,2})?$/.test(valor)) return null;
    const centimos = Math.round(Number(valor.replace(',', '.')) * 100);
    return Number.isSafeInteger(centimos) ? centimos : null;
  });

  protected readonly vuelto = computed(() => {
    const total = this.detalle()?.pedido.total;
    const recibido = this.recibidoEnCentimos();
    if (total == null || recibido == null) return null;
    const diferencia = recibido - Math.round(total * 100);
    return diferencia >= 0 ? diferencia / 100 : null;
  });

  protected readonly puedeRegistrar = computed(() => {
    const total = this.detalle()?.pedido.total ?? 0;
    return this.metodo() === 'EFECTIVO' && total > 0 && !this.registrandoPago() && !this.pago()
      && (this.metodo() !== 'EFECTIVO' || this.vuelto() !== null);
  });

  protected readonly pedidosFiltrados = computed(() => {
    const consulta = this.normalizar(this.busqueda().trim());
    return this.pedidos().filter((pedido) => this.coincideBusqueda(pedido, consulta));
  });

  protected readonly pagadosFiltrados = computed(() => {
    const consulta = this.normalizar(this.busqueda().trim());
    return this.pagados().filter((pago) => this.coincideBusqueda(pago, consulta));
  });

  protected cambiarVista(vista: 'pendientes' | 'pagados'): void {
    if (this.vista() === vista || this.cargando() || this.detalleEnCarga() !== null
        || this.cargandoComprobante()) return;
    this.vista.set(vista);
    this.errorDetalle.set('');
    this.errorComprobante.set('');
    this.cargarLista();
  }

  protected cargarLista(): void {
    if (this.vista() === 'pendientes') {
      this.cargarPendientes();
      return;
    }

    this.cargando.set(true);
    this.errorLista.set('');
    this.servicio.listarPagados()
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.cargando.set(false)))
      .subscribe({
        next: (pagos) => this.pagados.set(pagos),
        error: () => this.errorLista.set('No se pudieron cargar los pedidos pagados.'),
      });
  }

  ngOnInit(): void {
    this.cargarPendientes();
  }

  protected cargarPendientes(): void {
    this.cargando.set(true);
    this.errorLista.set('');
    this.servicio.listarPendientes()
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.cargando.set(false)))
      .subscribe({
        next: (pedidos) => this.pedidos.set(pedidos),
        error: () => this.errorLista.set('No se pudieron cargar los pedidos pendientes de cobro.'),
      });
  }

  protected verDetalle(idpedido: number): void {
    this.detalleEnCarga.set(idpedido);
    this.errorDetalle.set('');
    this.servicio.consultarPendiente(idpedido)
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.detalleEnCarga.set(null)))
      .subscribe({
        next: (detalle) => {
          this.metodo.set('EFECTIVO');
          this.recibido.set('');
          this.errorPago.set('');
          this.pago.set(null);
          this.detalle.set(detalle);
        },
        error: (error: HttpErrorResponse) => {
          if (error.status === 404) {
            this.pedidos.update((pedidos) => pedidos.filter((pedido) => pedido.idpedido !== idpedido));
            this.errorDetalle.set('Ese pedido ya no está pendiente de cobro.');
          } else {
            this.errorDetalle.set('No se pudo cargar el detalle del pedido.');
          }
        },
      });
  }

  protected registrarPago(evento: SubmitEvent): void {
    evento.preventDefault();
    const detalle = this.detalle();
    if (!detalle || !this.puedeRegistrar()) return;

    const datos: RegistroPagoCobranza = {
      metodo: this.metodo(),
      totalEsperado: detalle.pedido.total,
    };
    if (datos.metodo === 'EFECTIVO') {
      const recibido = this.recibidoEnCentimos();
      if (recibido === null) return;
      datos.montoRecibido = recibido / 100;
    }

    this.errorPago.set('');
    this.registrandoPago.set(true);
    this.servicio.registrarPago(detalle.pedido.idpedido, datos)
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.registrandoPago.set(false)))
      .subscribe({
        next: (pago) => this.pago.set(pago),
        error: (error: HttpErrorResponse) => {
          if (error.status === 404 || error.status === 409) {
            this.volverALista();
            this.errorDetalle.set(error.error?.mensaje || 'El pedido ya no se puede cobrar. Revisa la lista.');
          } else {
            this.errorPago.set(error.error?.mensaje || 'No se pudo confirmar el pago. Revisa el pedido antes de reintentar.');
          }
        },
      });
  }

  protected confirmarPagoIzipay(pago: PagoCobranzaConfirmado): void {
    if (pago.idpedido === this.detalle()?.pedido.idpedido) this.pago.set(pago);
  }

  protected abrirComprobante(pago: Pick<PagoResumenCobranza, 'idpedido' | 'idpago'>, evento: MouseEvent): void {
    if (this.cargandoComprobante()) return;
    this.origenComprobante = evento.currentTarget as HTMLElement;
    this.errorComprobante.set('');
    this.cargandoComprobante.set(true);
    this.servicio.consultarComprobante(pago.idpedido, pago.idpago)
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.cargandoComprobante.set(false)))
      .subscribe({
        next: (comprobante) => {
          this.comprobante.set(comprobante);
          this.dialogoComprobante().nativeElement.showModal();
        },
        error: () => this.errorComprobante.set('No se pudo abrir el comprobante. Puedes reintentar desde aquí.'),
      });
  }

  protected alCerrarComprobante(): void {
    this.comprobante.set(null);
    this.origenComprobante?.focus();
    this.origenComprobante = null;
  }

  protected imprimirComprobante(): void {
    this.dialogoComprobante().nativeElement.ownerDocument.defaultView?.print();
  }

  protected metodoTexto(metodo: string): string {
    return ({EFECTIVO: 'Efectivo', IZIPAY: 'Izipay', MIXTO: 'Mixto (Efectivo + Izipay)', TARJETA: 'Tarjeta', YAPE_PLIN: 'Yape/Plin'} as Record<string,string>)[metodo] ?? metodo;
  }

  protected volverALista(): void {
    this.errorComprobante.set('');
    this.pago.set(null);
    this.errorDetalle.set('');
    this.detalle.set(null);
    this.cargarPendientes();
  }

  protected codigo(idpedido: number): string {
    return '#P' + String(idpedido).padStart(5, '0');
  }

  protected referencia(pedido: {idpedido:number; cuenta?:number|null}): string {
    return pedido.cuenta==null ? this.codigo(pedido.idpedido) : '#C'+String(pedido.cuenta).padStart(5,'0');
  }

  protected pedidosCuenta(pedido: PedidoCobranza): string {
    return (pedido.pedidos ?? [pedido.idpedido]).map(id=>this.codigo(id)).join(', ');
  }

  protected cliente(pedido: Pick<PedidoCobranza, 'cliente'>): string {
    return pedido.cliente?.trim() || 'Sin cliente';
  }

  protected mesa(pedido: Pick<PedidoCobranza, 'mesa'>): string {
    return pedido.mesa === null ? 'Sin mesa' : 'Mesa ' + pedido.mesa;
  }

  protected origen(pedido: PedidoCobranza): string {
    return pedido.origenPedido === 'MESERO' ? 'Mesero' : (pedido.origenPedido || '—');
  }

  protected fecha(valor: string): string {
    const fecha = new Date(valor);
    return Number.isNaN(fecha.getTime()) ? '—' : FECHA.format(fecha);
  }

  protected importe(valor: number): string {
    return MONEDA.format(valor);
  }

  private coincideBusqueda(pedido: Pick<PedidoCobranza, 'idpedido' | 'cliente' | 'mesa' | 'cuenta' | 'pedidos'>, consulta: string): boolean {
    return [this.referencia(pedido), this.codigo(pedido.idpedido), String(pedido.idpedido), this.cliente(pedido), this.mesa(pedido), ...(pedido.pedidos ?? []).flatMap(id=>[String(id),this.codigo(id)])]
      .some((texto) => this.normalizar(texto).includes(consulta));
  }

  private normalizar(texto: string): string {
    return texto.toLocaleLowerCase('es-PE').normalize('NFD').replace(/[̀-ͯ]/g, '');
  }
}
