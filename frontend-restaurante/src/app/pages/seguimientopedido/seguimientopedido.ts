import { Cancelaciones } from '../cancelaciones/cancelaciones';
import { Autenticacionservice } from '../../services/autenticacionservice';
import { ActivatedRoute, Router } from '@angular/router';
import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, DestroyRef, inject, signal, TemplateRef } from '@angular/core';
import { NgbModal, NgbModalRef } from '@ng-bootstrap/ng-bootstrap';
import { finalize, forkJoin, takeUntil, timer } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { EstadoPedido } from '../../models/EstadoPedido';
import { MovimientoPedido, Pedido } from '../../models/Pedido';
import { PedidoConEstadoConTotal } from '../../models/presentacion/PedidoConEstado';
import { Pedidoservice } from '../../services/pedidoservice';

interface PestanaPedido {
  id: string;
  nombre: string;
  cantidad: number;
}

function normalizarTexto(valor: string | null | undefined): string {
  return (valor ?? '')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .trim()
    .toLowerCase();
}

function normalizarEstado(valor: string | null | undefined): string {
  return normalizarTexto(valor).replace(/\s+/g, '_').toUpperCase();
}

@Component({
  selector: 'app-seguimientopedido',
  imports: [CommonModule, Cancelaciones],
  templateUrl: './seguimientopedido.html',
  styleUrl: './seguimientopedido.css',
})
export class Seguimientopedido {
  private pedidoservice = inject(Pedidoservice);
  private ruta = inject(ActivatedRoute);
  private router = inject(Router);
  protected readonly esAdministrador = inject(Autenticacionservice).esAdministrador;
  private modalService = inject(NgbModal);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly esMesero = inject(Autenticacionservice).esMesero;
  protected readonly confirmandoQr = signal<number | null>(null);
  protected readonly errorQr = signal('');
  public readonly entregando = signal<number | null>(null);
  public readonly errorEntrega = signal('');
  private actualizando = false;

  public pausados = signal<number[]>([]);
  public pedidos = signal<Pedido[]>([]);
  public estados = signal<EstadoPedido[]>([]);
  public busqueda = signal('');
  public estadoSeleccionado = signal('');
  public paginaActual = signal(1);
  public cargando = signal(true);
  public error = signal(false);
  protected readonly historial = signal<MovimientoPedido[]>([]);
  protected readonly cargandoHistorial = signal(false);
  protected readonly errorHistorial = signal(false);
  public pedidoSeleccionado = signal<Pedido | null>(null);
  public pedidoACancelar = signal<Pedido | null>(null);
  public cancelando = signal(false);
  public motivoCancelacion = signal('');
  public fotoCancelacion = signal<File | null>(null);
  public mostrarCancelaciones = signal(false);
  public seleccionarFoto(evento: Event) {
    this.errorCancelacion.set(null);
    const archivo = (evento.target as HTMLInputElement).files?.[0] ?? null;
    if (archivo && (archivo.size > 5*1024*1024 || !['image/jpeg','image/png'].includes(archivo.type))) {
      this.errorCancelacion.set('Adjunta una foto JPG o PNG de hasta 5 MB.');
      this.fotoCancelacion.set(null); (evento.target as HTMLInputElement).value=''; return;
    }
    this.fotoCancelacion.set(archivo);
  }
  public errorCancelacion = signal<string | null>(null);
  public mensajeExito = signal<string | null>(null);
  public readonly porPagina = 5;

  private modalConfirmacionRef: NgbModalRef | null = null;

  private estadosPorId = computed(() => {
    const mapa = new Map<number, string>();

    for (const estado of this.estados()) {
      if (estado.idestado != null && estado.nombre) {
        mapa.set(estado.idestado, estado.nombre);
      }
    }

    return mapa;
  });

  private pedidosConEstado = computed<PedidoConEstadoConTotal[]>(() =>
    this.pedidos().map((pedido) => ({
      pedido,
      estado: this.estadoNormalizado(pedido),
      total: this.calcularTotal(pedido),
    })),
  );

  public pestanas = computed<PestanaPedido[]>(() => {
    const pedidos = this.pedidosConEstado();
    const definiciones = [
      { id: '', nombre: 'Todos' },
      { id: 'POR_CONFIRMAR', nombre: 'Por confirmar' },
      { id: 'PENDIENTE', nombre: 'Pendientes' },
      { id: 'EN_PREPARACION', nombre: 'En preparación' },
      { id: 'LISTO', nombre: 'Listo' },
      { id: 'EN_CAMINO', nombre: 'En camino a la mesa' },
      { id: 'ENTREGADO', nombre: 'Entregados' },
      { id: 'PAGADO', nombre: 'Pagados' },
      { id: 'CANCELADO', nombre: 'Cancelados' },
    ];

    return definiciones.map((pestana) => ({
      ...pestana,
      cantidad: pestana.id
        ? pedidos.filter(({ estado }) => estado === pestana.id).length
        : pedidos.length,
    }));
  });

  public pedidosFiltrados = computed<PedidoConEstadoConTotal[]>(() => {
    const termino = normalizarTexto(this.busqueda());
    const estado = this.estadoSeleccionado();

    return this.pedidosConEstado().filter(({ pedido, estado: estadoPedido }) => {
      if (estado && estadoPedido !== estado) {
        return false;
      }

      if (!termino) {
        return true;
      }

      const codigo = normalizarTexto(this.formatearCodigo(pedido.idpedido));
      const cliente = normalizarTexto(this.clienteTexto(pedido));
      const mesa = normalizarTexto(this.mesaTexto(pedido));

      return codigo.includes(termino) || cliente.includes(termino) || mesa.includes(termino);
    });
  });

  public totalPaginas = computed(() =>
    Math.max(1, Math.ceil(this.pedidosFiltrados().length / this.porPagina)),
  );

  public pedidosPaginados = computed<PedidoConEstadoConTotal[]>(() => {
    const pagina = Math.min(this.paginaActual(), this.totalPaginas());
    const inicio = (pagina - 1) * this.porPagina;

    return this.pedidosFiltrados().slice(inicio, inicio + this.porPagina);
  });

  public paginas = computed<(number | null)[]>(() => {
    const total = this.totalPaginas();
    const actual = Math.min(this.paginaActual(), total);

    if (total <= 5) {
      return Array.from({ length: total }, (_, indice) => indice + 1);
    }

    const visibles = new Set<number>([1, total, actual - 1, actual, actual + 1]);

    if (actual <= 3) {
      visibles.add(2);
      visibles.add(3);
      visibles.add(4);
    }

    if (actual >= total - 2) {
      visibles.add(total - 1);
      visibles.add(total - 2);
      visibles.add(total - 3);
    }

    const ordenadas = [...visibles]
      .filter((pagina) => pagina >= 1 && pagina <= total)
      .sort((a, b) => a - b);
    const resultado: (number | null)[] = [];

    ordenadas.forEach((pagina, indice) => {
      if (indice > 0 && pagina - ordenadas[indice - 1] > 1) {
        resultado.push(null);
      }

      resultado.push(pagina);
    });

    return resultado;
  });

  constructor() {
    this.ruta.queryParamMap.pipe(takeUntilDestroyed()).subscribe(parametros => {
      const estado = parametros.get('estado') ?? '';
      if (['', 'POR_CONFIRMAR', 'PENDIENTE', 'EN_PREPARACION', 'LISTO', 'EN_CAMINO', 'ENTREGADO', 'PAGADO', 'CANCELADO'].includes(estado)) {
        this.estadoSeleccionado.set(estado);
        this.paginaActual.set(1);
      }
    });
    this.cargarDatos();
    timer(10000, 10000).pipe(takeUntilDestroyed()).subscribe(() => this.cargarDatos(true));
  }

  public cargarDatos(silencioso = false) {
    if (this.entregando() !== null || this.actualizando || this.confirmandoQr() !== null || this.cancelando() || this.pedidoACancelar() !== null) return;
    this.actualizando = true;
    if (!silencioso) this.cargando.set(true);
    this.error.set(false);

    forkJoin({
      pedidos: this.pedidoservice.listarpedidos(),
      solicitudes: this.pedidoservice.listarSolicitudesQr(),
      estados: this.pedidoservice.listarestados(),
      pausados: this.pedidoservice.pausados(),
    })
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => { this.cargando.set(false); this.actualizando = false; }),
      )
      .subscribe({
        next: ({ pedidos, solicitudes, estados, pausados }) => {
          this.pausados.set(pausados);
          const unicos = new Map((pedidos ?? []).map((pedido) => [pedido.idpedido, pedido]));
          for (const solicitud of solicitudes ?? []) unicos.set(solicitud.idpedido, solicitud);
          this.pedidos.set([...unicos.values()].sort((a, b) => {
            const qrA = this.esSolicitudQr(a) ? 1 : 0;
            const qrB = this.esSolicitudQr(b) ? 1 : 0;
            return qrB - qrA || b.idpedido - a.idpedido;
          }));
          this.estados.set(estados ?? []);
          if (!silencioso) this.paginaActual.set(1);
        },
        error: () => {
          this.error.set(true);
        },
      });
  }

  public esSolicitudQr(pedido: Pedido): boolean {
    return pedido.origenPedido === 'QR' && normalizarEstado(pedido.estado?.nombre) === 'POR_CONFIRMAR';
  }

  public puedeConfirmarQr(pedido: Pedido): boolean {
    return (this.esAdministrador() || this.esMesero()) && this.esSolicitudQr(pedido) && !this.pausados().includes(pedido.idpedido);
  }

  public confirmarSolicitudQr(pedido: Pedido): void {
    if (this.entregando() !== null || !this.puedeConfirmarQr(pedido) || this.confirmandoQr() !== null || this.actualizando || this.cancelando() || this.pedidoACancelar() !== null) return;
    this.confirmandoQr.set(pedido.idpedido);
    this.errorQr.set('');
    this.mensajeExito.set(null);
    this.pedidoservice.confirmarSolicitudQr(pedido.idpedido).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => {
        this.confirmandoQr.set(null);
        this.cargarDatos(true);
      }),
    ).subscribe({
      next: () => {
        const pendiente = this.estados().find((estado) => normalizarEstado(estado.nombre) === 'PENDIENTE');
        if (pendiente) this.pedidos.update((pedidos) => pedidos.map((item) => item.idpedido === pedido.idpedido
          ? { ...item, estado: pendiente } : item));
        this.mensajeExito.set(`Pedido ${this.formatearCodigo(pedido.idpedido)} confirmado y enviado a Cocina.`);
        if (this.pedidoSeleccionado()?.idpedido === pedido.idpedido) this.modalService.dismissAll('confirmado');
      },
      error: (error: HttpErrorResponse) => this.errorQr.set(error.error?.mensaje ?? 'No se pudo confirmar la solicitud. Intenta nuevamente.'),
    });
  }

  public puedeEntregar(pedido: Pedido): boolean {
    return (this.esMesero() || this.esAdministrador()) && this.estadoNormalizado(pedido) === 'EN_CAMINO' && !this.pausados().includes(pedido.idpedido);
  }

  public confirmarEntrega(pedido: Pedido): void {
    if (!this.puedeEntregar(pedido) || this.entregando() !== null || this.actualizando
        || this.confirmandoQr() !== null || this.cancelando() || this.pedidoACancelar() !== null) return;
    this.entregando.set(pedido.idpedido);
    this.errorEntrega.set('');
    this.mensajeExito.set(null);
    this.pedidoservice.confirmarEntrega(pedido.idpedido).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => { this.entregando.set(null); this.cargarDatos(true); }),
    ).subscribe({
      next: (guardado) => {
        this.pedidos.update(pedidos => pedidos.map(item => item.idpedido === guardado.idpedido ? guardado : item));
        if (this.pedidoSeleccionado()?.idpedido === guardado.idpedido) {
          this.pedidoSeleccionado.set(guardado);
          this.modalService.dismissAll('entregado');
        }
        this.mensajeExito.set(`Entrega del pedido ${this.formatearCodigo(guardado.idpedido)} confirmada. Ya está disponible para cobrar.`);
      },
      error: (error: HttpErrorResponse) => this.errorEntrega.set(
        error.error?.mensaje ?? 'No se pudo confirmar la entrega. Revisa el estado e intenta nuevamente.'),
    });
  }

  public actualizarBusqueda(evento: Event) {
    const input = evento.target as HTMLInputElement;
    this.busqueda.set(input.value);
    this.paginaActual.set(1);
  }

  public cambiarPestana(id: string) {
    this.estadoSeleccionado.set(id);
    this.paginaActual.set(1);
    void this.router.navigate([], {
      relativeTo: this.ruta,
      queryParams: { estado: id || null },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }

  public irPagina(pagina: number) {
    if (pagina < 1 || pagina > this.totalPaginas()) {
      return;
    }

    this.paginaActual.set(pagina);
  }

  public paginaAnterior() {
    this.irPagina(this.paginaActual() - 1);
  }

  public paginaSiguiente() {
    this.irPagina(this.paginaActual() + 1);
  }

  public verPedido(pedido: Pedido, template: TemplateRef<unknown>) {
    this.pedidoSeleccionado.set(pedido);
    this.historial.set([]);
    this.errorHistorial.set(false);
    this.cargandoHistorial.set(true);
    const modal = this.modalService.open(template, {
      ariaLabelledBy: 'consulta-pedido-titulo',
      centered: true,
      size: 'lg',
      scrollable: true,
    });
    if (this.esSolicitudQr(pedido)) {
      this.cargandoHistorial.set(false);
      return;
    }
    forkJoin({
      pedido: this.pedidoservice.consultarPedido(pedido.idpedido),
      historial: this.pedidoservice.consultarHistorial(pedido.idpedido),
    }).pipe(
      takeUntil(modal.hidden),
      finalize(() => this.cargandoHistorial.set(false)),
    ).subscribe({
      next: ({ pedido, historial }) => {
        this.pedidoSeleccionado.set(pedido);
        this.historial.set(historial);
      },
      error: () => this.errorHistorial.set(true),
    });
  }

  public puedeCancelar(pedido: Pedido | null): boolean {
    if (pedido === null || this.entregando() !== null || this.cancelando() || this.confirmandoQr() !== null) return false;
    return (this.esAdministrador() || this.esMesero())
      && !this.pausados().includes(pedido.idpedido) && ['POR_CONFIRMAR','PENDIENTE','EN_PREPARACION','LISTO','EN_CAMINO','ENTREGADO'].includes(this.estadoNormalizado(pedido));
  }

  public abrirConfirmacionCancelacion(pedido: Pedido, template: TemplateRef<unknown>): void {
    if (!this.puedeCancelar(pedido) || this.modalConfirmacionRef !== null) {
      return;
    }

    this.motivoCancelacion.set('');
    this.fotoCancelacion.set(null);
    this.pedidoACancelar.set(pedido);
    this.errorCancelacion.set(null);
    this.mensajeExito.set(null);

    const modalRef = this.modalService.open(template, {
      centered: true,
      size: 'lg',
      backdrop: 'static',
      keyboard: false,
    });

    this.modalConfirmacionRef = modalRef;
    modalRef.result.then(
      () => {
        this.modalConfirmacionRef = null;
        this.pedidoACancelar.set(null);
      },
      () => {
        this.modalConfirmacionRef = null;
        this.pedidoACancelar.set(null);
      },
    );
  }

  public confirmarCancelacion(): void {
    const pedido = this.pedidoACancelar();

    if (pedido === null || !this.puedeCancelar(pedido) || !this.motivoCancelacion().trim() || this.motivoCancelacion().trim().length > 500) {
      return;
    }

    this.cancelando.set(true);
    this.errorCancelacion.set(null);
    this.mensajeExito.set(null);

    this.pedidoservice
      .cancelarpedido(pedido.idpedido, this.motivoCancelacion().trim(), this.fotoCancelacion())
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.cancelando.set(false)))
      .subscribe({
        next: (registro) => {
          this.mensajeExito.set(registro.estado === 'CANCELADA'
            ? `Pedido ${this.formatearCodigo(registro.idpedido)} cancelado. Se conservó el motivo y la evidencia adjunta.`
            : `Solicitud enviada al administrador para el pedido ${this.formatearCodigo(registro.idpedido)}. Cocina debe detener su preparación.`);
          this.modalService.dismissAll('cancelado');
          this.modalConfirmacionRef = null;
          this.pedidoACancelar.set(null);
          this.mostrarCancelaciones.set(true);
          this.cancelando.set(false);
          this.cargarDatos(true);
        },
        error: (error: HttpErrorResponse) => {
          const mensaje =
            error.error?.mensaje ?? 'No se pudo cancelar el pedido. Inténtalo nuevamente.';

          this.errorCancelacion.set(mensaje);

          if (error.status === 409 && /ya se encuentra cancelado/i.test(mensaje)) {
            this.cargarDatos();
            this.modalService.dismissAll('cancelado');
            this.modalConfirmacionRef = null;
            this.pedidoACancelar.set(null);
          }
        },
      });
  }

  public formatearCodigo(idpedido: number): string {
    return `#P${String(idpedido).padStart(5, '0')}`;
  }

  public formatearFecha(fecha: string): string {
    const fechaPedido = new Date(fecha);

    if (Number.isNaN(fechaPedido.getTime())) {
      return '—';
    }

    const meses = [
      'ene',
      'feb',
      'mar',
      'abr',
      'may',
      'jun',
      'jul',
      'ago',
      'sep',
      'oct',
      'nov',
      'dic',
    ];
    const dia = String(fechaPedido.getDate()).padStart(2, '0');
    const mes = meses[fechaPedido.getMonth()];
    const hora = String(fechaPedido.getHours()).padStart(2, '0');
    const minutos = String(fechaPedido.getMinutes()).padStart(2, '0');

    return `${dia} ${mes} · ${hora}:${minutos}`;
  }

  public formatearPrecio(valor: number): string {
    return `S/ ${Number(valor ?? 0).toFixed(2)}`;
  }

  public calcularTotal(pedido: Pedido): number {
    return (pedido.detalles ?? []).reduce(
      (total, detalle) =>
        total + Number(detalle.cantidad ?? 0) * Number(detalle.precioUnitario ?? 0),
      0,
    );
  }

  public clienteTexto(pedido: Pedido): string {
    return pedido.cliente?.nombre?.trim() || 'Sin cliente';
  }

  public mesaTexto(pedido: Pedido): string {
    return pedido.mesa?.numero != null ? `Mesa ${pedido.mesa.numero}` : 'Sin asignar';
  }

  public estadoNormalizado(pedido: Pedido): string {
    const estado = pedido.estado;
    const nombreEstado =
      estado?.idestado != null
        ? (this.estadosPorId().get(estado.idestado) ?? estado.nombre)
        : estado?.nombre;

    return normalizarEstado(nombreEstado);
  }

  public estadoTexto(estado: string): string {
    const nombres: Record<string, string> = {
      POR_CONFIRMAR: 'Por confirmar',
      PENDIENTE: 'Pendiente',
      EN_PREPARACION: 'En preparación',
      LISTO: 'Listo',
      EN_CAMINO: 'En camino a la mesa',
      ENTREGADO: 'Entregado',
      PAGADO: 'Pagado',
      CANCELADO: 'Cancelado',
    };

    return nombres[estado] ?? 'Sin estado';
  }

  public claseEstado(estado: string): string {
    return estado ? `estado-${estado.toLowerCase().replace(/_/g, '-')}` : 'estado-sin-estado';
  }
}

