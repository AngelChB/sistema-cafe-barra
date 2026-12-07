import { appsettings } from '../../configuracion/appsettings';
import { HttpClient } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Pedidosqrservice } from '../../services/pedidosqrservice';
import { Subject, catchError, combineLatest, exhaustMap, map, of, startWith, switchMap, takeWhile, timer } from 'rxjs';

interface EstadoQr { idpedido: number; mesa: number; estado: string; }
interface Consulta { pedido: EstadoQr | null; error: string; detener: boolean; }

@Component({
  imports: [RouterLink],
  templateUrl: './seguimientoqr.html',
  styleUrl: './seguimientoqr.css',
})
export class Seguimientoqr {
  private readonly http = inject(HttpClient);
  private readonly ruta = inject(ActivatedRoute);
  private readonly pedidosqr = inject(Pedidosqrservice);
  private readonly refrescar = new Subject<void>();
  private claveActual = '';
  protected readonly pedido = signal<EstadoQr | null>(null);
  protected readonly numeroMesa = signal<number | null>(null);
  protected readonly error = signal('');
  protected readonly cargando = signal(true);
  protected readonly actualizado = signal('');
  protected readonly etapas = [
    { codigo: 'POR_CONFIRMAR', nombre: 'Por confirmar', mensaje: 'El mesero revisará tu solicitud.' },
    { codigo: 'PENDIENTE', nombre: 'Aceptado', mensaje: 'El mesero aceptó tu pedido y lo envió a cocina.' },
    { codigo: 'EN_PREPARACION', nombre: 'En preparación', mensaje: 'Cocina está preparando tu pedido.' },
    { codigo: 'LISTO', nombre: 'Listo', mensaje: 'Tu pedido está listo para que el personal lo lleve a tu mesa.' },
    { codigo: 'EN_CAMINO', nombre: 'En camino a la mesa', mensaje: 'Tu pedido salió de Cocina. El mesero confirmará la entrega en tu mesa.' },
    { codigo: 'ENTREGADO', nombre: 'Entregado', mensaje: 'Tu pedido ya fue entregado. Puedes solicitar la cuenta al personal.' },
    { codigo: 'PAGADO', nombre: 'Pagado', mensaje: 'Tu pago fue registrado. ¡Gracias por visitarnos!' },
  ];
  protected readonly estado = computed(() => this.pedido()?.estado?.trim().replace(/\s+/g, '_').toUpperCase() ?? '');
  protected readonly cancelado = computed(() => this.estado() === 'CANCELADO');
  protected readonly indice = computed(() => this.etapas.findIndex(etapa => etapa.codigo === this.estado()));
  protected readonly etapaActual = computed(() => this.etapas[this.indice()] ?? null);
  protected readonly codigo = computed(() => '#P' + String(this.pedido()?.idpedido ?? '').padStart(5, '0'));
  protected readonly terminado = computed(() => ['PAGADO', 'CANCELADO'].includes(this.estado()));

  constructor() {
    combineLatest([this.ruta.paramMap, this.refrescar.pipe(startWith(undefined))]).pipe(
      switchMap(([parametros]) => {
        const mesa = parametros.get('mesa') ?? '';
        const id = parametros.get('pedido') ?? '';
        const clave = mesa + '/' + id;
        if (clave !== this.claveActual) { this.pedido.set(null); this.actualizado.set(''); }
        this.claveActual = clave;
        this.error.set('');
        this.cargando.set(true);
        const valido = (valor: string) => /^[1-9][0-9]{0,9}$/.test(valor) && Number(valor) <= 2147483647;
        this.numeroMesa.set(valido(mesa) ? Number(mesa) : null);
        if (!valido(mesa) || !valido(id)) {
          return of<Consulta>({ pedido: null, error: 'El enlace de seguimiento no es válido. Consulta al mesero.', detener: true });
        }
        return timer(0, 10000).pipe(
          exhaustMap(() => this.http.get<EstadoQr>(`${appsettings.apiurl}carta-publica/${mesa}/pedidos/${id}/estado`).pipe(
            map(pedido => ({ pedido, error: '', detener: ['PAGADO', 'CANCELADO'].includes(pedido.estado.trim().toUpperCase()) })),
            catchError(error => of<Consulta>({ pedido: null,
              error: [401, 403, 404].includes(error.status)
                ? 'No se puede consultar este pedido. Abre el enlace en el navegador desde el que lo enviaste o consulta al mesero.'
                : 'No se pudo actualizar el estado. Reintentaremos automáticamente; también puedes pulsar Actualizar.',
              detener: [401, 403, 404].includes(error.status),
            })),
          )),
          takeWhile(resultado => !resultado.detener, true),
        );
      }),
      takeUntilDestroyed(),
    ).subscribe(resultado => {
      this.cargando.set(false);
      this.error.set(resultado.error);
      if (resultado.pedido) {
        this.pedido.set(resultado.pedido);
        this.actualizado.set(new Date().toLocaleTimeString('es-PE', { hour: '2-digit', minute: '2-digit', second: '2-digit' }));
      }
    });
  }

  protected actualizar() { this.refrescar.next(); }
  protected nuevoPedido() { this.pedidosqr.nuevoPedido(); }
}
