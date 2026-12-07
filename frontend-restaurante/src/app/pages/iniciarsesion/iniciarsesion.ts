import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Autenticacionservice } from '../../services/autenticacionservice';

@Component({
  selector: 'app-iniciarsesion',
  templateUrl: './iniciarsesion.html',
  styleUrl: './iniciarsesion.css',
})
export class Iniciarsesion {
  private readonly autenticacion = inject(Autenticacionservice);
  private readonly router = inject(Router);

  protected readonly login = signal('');
  protected readonly contrasena = signal('');
  protected readonly recordarme = signal(true);
  protected readonly aviso = signal('');
  protected readonly procesando = signal(false);

  protected actualizarLogin(evento: Event): void {
    this.login.set((evento.target as HTMLInputElement).value);
    this.aviso.set('');
  }

  protected actualizarContrasena(evento: Event): void {
    this.contrasena.set((evento.target as HTMLInputElement).value);
    this.aviso.set('');
  }

  protected alternarRecordarme(evento: Event): void {
    this.recordarme.set((evento.target as HTMLInputElement).checked);
  }

  protected intentarIngresar(evento: Event): void {
    evento.preventDefault();

    if (this.procesando()) {
      return;
    }

    const login = this.login().trim();
    const clave = this.contrasena();

    if (!login || !clave) {
      this.aviso.set('Ingresa tu usuario y tu contraseña para continuar.');
      return;
    }

    this.procesando.set(true);

    this.autenticacion.iniciarSesion(login, clave).subscribe({
      next: (sesion) => {
        this.procesando.set(false);
        this.router.navigateByUrl(this.autenticacion.destinoSesion(sesion));
      },
      error: (error) => {
        this.procesando.set(false);
        this.aviso.set(this.describirError(error));
      },
    });
  }

  private describirError(error: unknown): string {
    if (error instanceof HttpErrorResponse) {
      if (error.status === 401) {
        return 'Usuario o contraseña incorrectos.';
      }
      if (error.status === 403) {
        return 'Operación bloqueada por seguridad. Vuelve a intentarlo.';
      }
      if (error.status === 0) {
        return 'No se pudo conectar con el servidor. Verifica tu conexión e inténtalo de nuevo.';
      }
    }
    return 'No se pudo iniciar sesión. Inténtalo nuevamente.';
  }

  protected recuperarClave(): void {
    this.router.navigateByUrl('/recuperar');
  }
}
