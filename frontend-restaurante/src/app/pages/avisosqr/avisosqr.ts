import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { EMPTY, Subscription, catchError, exhaustMap, of, switchMap, timer } from 'rxjs';
import { Pedido } from '../../models/Pedido';
import { Autenticacionservice } from '../../services/autenticacionservice';
import { Pedidoservice } from '../../services/pedidoservice';

@Component({
  selector: 'app-avisos-qr',
  imports: [RouterLink],
  templateUrl: './avisosqr.html',
  styleUrl: './avisosqr.css',
})
export class Avisosqr {
  private readonly autenticacion = inject(Autenticacionservice);
  private readonly pedidoservice = inject(Pedidoservice);
  private readonly destroyRef = inject(DestroyRef);
  private readonly conocidos = new Set<number>();
  private cierreAutomatico?: Subscription;
  protected readonly pendientes = signal<Pedido[]>([]);
  protected readonly aviso = signal<Pedido[]>([]);
  protected readonly error = signal(false);
  protected readonly cargando = signal(true);
  protected readonly cantidad = computed(() => this.pendientes().length);
  protected readonly destinatario = computed(() => {
    const opciones = this.autenticacion.opciones();
    const administrador = this.autenticacion.esAdministrador();
    const puedeVer = opciones.some(opcion => opcion.endpoint === '/seguimiento');
    const puedeConsultar = administrador || opciones.some(opcion => opcion.endpoint === '/pedidos');
    return puedeVer && puedeConsultar && (administrador || this.autenticacion.esMesero())
      ? this.autenticacion.usuarioId() : null;
  });
  protected readonly mesasAviso = computed(() => {
    const mesas = [...new Set(this.aviso().map(pedido => pedido.mesa?.numero).filter(numero => numero != null))];
    return mesas.length ? (mesas.length === 1 ? 'Mesa ' : 'Mesas ') + mesas.join(', ') : 'Revisa la mesa del pedido';
  });

  constructor() {
    toObservable(this.destinatario).pipe(
      switchMap(idusuario => {
        this.conocidos.clear();
        this.pendientes.set([]);
        this.cerrarAviso();
        this.error.set(false);
        this.cargando.set(true);
        if (idusuario === null) return EMPTY;
        return timer(0, 10000).pipe(
          exhaustMap(() => this.pedidoservice.listarSolicitudesQr().pipe(catchError(() => of(null)))),
        );
      }),
      takeUntilDestroyed(),
    ).subscribe(pedidos => {
      this.cargando.set(false);
      this.error.set(pedidos === null);
      if (pedidos === null) { this.cerrarAviso(); return; }
      const solicitudes = [...new Map(pedidos.filter(pedido => pedido.origenPedido === 'QR'
        && pedido.estado?.nombre?.trim().toUpperCase() === 'POR_CONFIRMAR')
        .map(pedido => [pedido.idpedido, pedido])).values()];
      const nuevos = solicitudes.filter(pedido => !this.conocidos.has(pedido.idpedido));
      for (const pedido of solicitudes) this.conocidos.add(pedido.idpedido);
      this.pendientes.set(solicitudes);
      if (nuevos.length) {
        this.cerrarAviso();
        this.aviso.set(nuevos);
        this.cierreAutomatico = timer(10000).pipe(takeUntilDestroyed(this.destroyRef))
          .subscribe(() => this.cerrarAviso());
      } else {
        const ids = new Set(solicitudes.map(pedido => pedido.idpedido));
        this.aviso.update(anteriores => anteriores.filter(pedido => ids.has(pedido.idpedido)));
      }
    });
  }

  protected cerrarAviso() {
    this.cierreAutomatico?.unsubscribe();
    this.aviso.set([]);
  }
}
