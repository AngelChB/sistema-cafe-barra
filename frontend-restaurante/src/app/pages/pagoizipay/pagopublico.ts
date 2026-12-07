import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Pagoizipay } from './pagoizipay';

@Component({
  imports: [RouterLink, Pagoizipay],
  template: `<main class="container py-4" style="max-width:720px">
    <img src="/assets/logo-gestion-restaurante.png" alt="Gestión Restaurante" width="140" class="d-block mx-auto mb-4" />
    @if (mesa() && pedido()) {
      <a class="d-inline-block mb-3" [routerLink]="['/carta',mesa(),'pedido',pedido()]">← Volver al pedido</a>
      <h1 class="h4 mb-3">Pagar cuenta de la mesa {{ mesa() }}</h1>
      <p>El importe reúne todos los pedidos de esta cuenta, no solo el pedido desde el que abriste este enlace.</p>
      <app-pago-izipay [idpedido]="pedido()!" [mesa]="mesa()!" />
    } @else { <p role="alert">El enlace de pago no es válido. Consulta con el mesero.</p> }
  </main>`,
})
export class Pagopublico {
  readonly mesa = signal<number | null>(null);
  readonly pedido = signal<number | null>(null);
  constructor() {
    inject(ActivatedRoute).paramMap.pipe(takeUntilDestroyed()).subscribe(p => {
      const numero = (s: string | null) => s && /^[1-9][0-9]{0,9}$/.test(s) && Number(s) <= 2147483647 ? Number(s) : null;
      this.mesa.set(numero(p.get('mesa'))); this.pedido.set(numero(p.get('pedido')));
    });
  }
}
