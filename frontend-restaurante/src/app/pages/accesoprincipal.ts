import { Component, computed, inject } from '@angular/core';
import { Autenticacionservice } from '../services/autenticacionservice';
import { Principalproducto } from './principalproducto/principalproducto';

@Component({
  imports: [Principalproducto],
  template: `
    @if (puedeVerProductos()) {
      <app-principalproducto />
    } @else {
      <section class="container py-4" aria-labelledby="titulo-acceso">
        <h1 id="titulo-acceso" class="h4">Acceso limitado</h1>
        <p>Tu cuenta no tiene opciones disponibles. Puedes cerrar sesión desde el menú.</p>
      </section>
    }
  `,
})
export class AccesoPrincipal {
  private readonly autenticacion = inject(Autenticacionservice);
  protected readonly puedeVerProductos = computed(() =>
    this.autenticacion.opciones().some((opcion) => opcion.endpoint === '/'),
  );
}
