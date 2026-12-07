import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Subject, catchError, exhaustMap, map, merge, of, switchMap, timer } from 'rxjs';
import { PedidoClienteQr, Pedidosqrservice } from '../../services/pedidosqrservice';

@Component({
  imports: [CurrencyPipe, DatePipe, RouterLink],
  templateUrl: './mispedidosqr.html',
  styleUrls: ['../seguimientoqr/seguimientoqr.css', './mispedidosqr.css'],
})
export class Mispedidosqr {
  private readonly ruta = inject(ActivatedRoute);
  private readonly servicio = inject(Pedidosqrservice);
  private readonly refrescar = new Subject<void>();
  protected readonly pedidos = signal<PedidoClienteQr[]>([]);
  protected readonly mesa = signal<number | null>(null);
  protected readonly cargando = signal(true);
  protected readonly error = signal('');
  protected readonly actualizado = signal('');

  constructor() {
    this.ruta.paramMap.pipe(
      switchMap(parametros => {
        this.pedidos.set([]); this.error.set(''); this.cargando.set(true); this.actualizado.set('');
        const numero = parametros.get('mesa') ?? '';
        if (!/^[1-9][0-9]{0,9}$/.test(numero) || Number(numero) > 2147483647) {
          this.mesa.set(null);
          return of({ pedidos: null, error: 'El código de mesa no es válido. Consulta al mesero.' });
        }
        this.mesa.set(Number(numero));
        return merge(timer(0, 10000), this.refrescar).pipe(
          exhaustMap(() => this.servicio.listar(Number(numero)).pipe(
            map(pedidos => ({ pedidos, error: '' })),
            catchError(() => of({ pedidos: null, error: 'No se pudieron actualizar tus pedidos. Puedes volver a intentarlo.' })),
          )),
        );
      }),
      takeUntilDestroyed(),
    ).subscribe(resultado => {
      this.cargando.set(false); this.error.set(resultado.error);
      if (resultado.pedidos !== null) {
        this.pedidos.set(resultado.pedidos);
        this.actualizado.set(new Date().toLocaleTimeString('es-PE', {hour:'2-digit',minute:'2-digit',second:'2-digit'}));
      }
    });
  }

  protected actualizar() { this.refrescar.next(); }
  protected nuevoPedido() { this.servicio.nuevoPedido(); }
  protected codigo(id: number) { return '#P' + String(id).padStart(5, '0'); }
  protected nombreEstado(estado: string) {
    const nombres: Record<string, string> = { POR_CONFIRMAR:'Por confirmar', PENDIENTE:'Aceptado',
      EN_PREPARACION:'En preparación', LISTO:'Listo', EN_CAMINO:'En camino a la mesa', ENTREGADO:'Entregado', PAGADO:'Pagado', CANCELADO:'Cancelado' };
    return nombres[estado.trim().toUpperCase()] ?? 'Consulta al mesero';
  }
}
