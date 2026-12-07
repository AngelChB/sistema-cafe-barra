import { DOCUMENT } from '@angular/common';
import {
  Component,
  ElementRef,
  HostListener,
  Injector,
  afterNextRender,
  computed,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';
import { Avisosqr } from './pages/avisosqr/avisosqr';
import { Autenticacionservice } from './services/autenticacionservice';

const ICONOS: Record<string, string> = {
  '/': 'bi-box-seam',
  '/pedidos': 'bi-receipt',
  '/seguimiento': 'bi-eye',
  '/cobranza': 'bi-credit-card',
  '/personal': 'bi-people',
};

@Component({
  imports: [RouterLink, RouterLinkActive, RouterOutlet, Avisosqr],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App {
  private readonly router = inject(Router);
  private readonly documento = inject(DOCUMENT);
  private readonly injector = inject(Injector);
  private readonly autenticacion = inject(Autenticacionservice);

  private readonly urlActual = toSignal(
    this.router.events.pipe(
      filter((evento): evento is NavigationEnd => evento instanceof NavigationEnd),
      map((evento) => evento.urlAfterRedirects),
    ),
    { initialValue: this.router.url },
  );

  private readonly botonMenu = viewChild<ElementRef<HTMLButtonElement>>('botonMenu');
  private readonly menu = viewChild<ElementRef<HTMLElement>>('navegacion');

  protected readonly menuAbierto = signal(false);
  protected readonly cerrandoSesion = signal(false);
  protected readonly errorCierre = signal('');
  protected readonly opciones = this.autenticacion.opciones;

  protected readonly tituloSeccion = computed(() => {
    const ruta = this.urlActual().split('?')[0].split('#')[0];

    return this.opciones().find((opcion) => opcion.endpoint === ruta)?.nombre ?? 'Gestión Restaurante';
  });

  protected readonly esLogin = computed(() => {
    const ruta = this.urlActual().split('?')[0].split('#')[0];

    return ruta === '/login' || ruta === '/recuperar' || ruta.startsWith('/carta/');
  });

  @HostListener('document:keydown.escape')
  protected alPresionarEscape(): void {
    if (this.menuAbierto()) {
      this.cerrarMenu();
    }
  }

  @HostListener('window:resize')
  protected alRedimensionar(): void {
    if (this.menuAbierto() && window.innerWidth > 767) {
      this.cerrarMenu(false);
    }
  }

  protected alternarMenu(): void {
    if (this.menuAbierto()) {
      this.cerrarMenu();
      return;
    }

    this.abrirMenu();
  }

  protected abrirMenu(): void {
    if (this.menuAbierto()) {
      return;
    }

    this.menuAbierto.set(true);
    this.documento.body.classList.add('menu-abierto');
    this.enfocarTrasRender(() => this.menu()?.nativeElement.querySelector<HTMLElement>('.nav-item'));
  }

  protected cerrarMenu(devolverFoco = true): void {
    if (!this.menuAbierto()) {
      return;
    }

    this.menuAbierto.set(false);
    this.documento.body.classList.remove('menu-abierto');

    if (devolverFoco) {
      this.enfocarTrasRender(() => this.botonMenu()?.nativeElement);
    }
  }

  protected cerrarSesion(): void {
    if (this.cerrandoSesion()) {
      return;
    }

    this.cerrandoSesion.set(true);
    this.errorCierre.set('');

    this.autenticacion.cerrarSesion().subscribe({
      next: () => this.finalizarCierre(),
      error: () => {
        this.cerrandoSesion.set(false);
        this.errorCierre.set('No se pudo cerrar la sesión. Vuelve a intentarlo.');
      },
    });
  }

  protected iconoOpcion(endpoint: string): string {
    return ICONOS[endpoint] ?? 'bi-grid';
  }

  private finalizarCierre(): void {
    this.cerrandoSesion.set(false);
    this.cerrarMenu(false);
    this.router.navigateByUrl('/login');
  }

  private enfocarTrasRender(elemento: () => HTMLElement | null | undefined): void {
    afterNextRender(
      () => {
        this.documento.defaultView?.requestAnimationFrame(() => elemento()?.focus());
      },
      { injector: this.injector },
    );
  }
}
