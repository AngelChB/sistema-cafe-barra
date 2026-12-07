import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { finalize, switchMap } from 'rxjs';
import { appsettings } from '../../configuracion/appsettings';
import { Autenticacionservice } from '../../services/autenticacionservice';

@Component({
  selector: 'app-recuperar',
  imports: [RouterLink],
  templateUrl: './recuperar.html',
  styles: [`
    .recuperar {
      min-height: 100dvh;
      display: grid;
      place-items: center;
      padding: 24px;
      background: var(--rest-sidebar) url('/assets/fondo-cuentas.png') center / cover no-repeat;
    }
    .panel { width: min(100%, 430px); background: #fff; border-radius: 12px; padding: 28px; }
    .logo-recuperacion {
      display: block;
      width: min(100%, 190px);
      aspect-ratio: 3 / 2;
      margin: 0 auto 20px;
      background: var(--rest-sidebar);
      mask: url('/assets/logo-gestion-restaurante.png') center / contain no-repeat;
    }
    .btn-restaurante { color: #fff; background: var(--rest-primario); }

    .btn-volver {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      gap: 8px;
      min-height: 44px;
      border: 1px solid var(--rest-primario);
      color: var(--rest-primario);
      background: var(--rest-superficie);
      font-weight: 600;
    }

    .btn-volver:hover,
    .btn-volver:focus-visible {
      color: #fff;
      background: var(--rest-primario);
      border-color: var(--rest-primario);
    }
  `],
})
export class Recuperar {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(Autenticacionservice);
  private readonly enlace = new URLSearchParams(inject(ActivatedRoute).snapshot.fragment ?? '');
  protected readonly token = this.enlace.get('token');
  protected readonly verificacion = this.enlace.get('verificar');
  protected readonly trabajando = signal(false);
  protected readonly mensaje = signal('');
  protected readonly error = signal('');
  protected readonly terminado = signal(false);

  protected enviar(evento: SubmitEvent, login: string, clave: string, repetir: string): void {
    evento.preventDefault();
    if (this.trabajando() || this.terminado()) return;
    this.error.set('');
    if (this.token && (clave !== repetir || !clave.trim() || clave.length < 8 || clave.length > 72)) {
      this.error.set('Escribe dos contraseñas iguales de 8 a 72 caracteres.');
      return;
    }
    const accion = this.verificacion ? 'verificar' : this.token ? 'restablecer' : 'solicitar';
    const datos = this.verificacion ? { token: this.verificacion }
      : this.token ? { token: this.token, clave } : { login: login.trim() };

    this.trabajando.set(true);
    this.auth.obtenerCsrf().pipe(
      switchMap(() => this.http.post(appsettings.apiurl + 'auth/recuperacion/' + accion, datos)),
      finalize(() => this.trabajando.set(false)),
    ).subscribe({
      next: () => {
        this.terminado.set(true);
        this.mensaje.set(this.verificacion ? 'Correo verificado. Ya puedes usarlo para recuperar tu cuenta.'
          : this.token ? 'Contraseña actualizada. Vuelve a iniciar sesión.'
          : 'Si tu cuenta tiene un correo verificado, recibirás un enlace de recuperación.');
      },
      error: (error: HttpErrorResponse) => {
        this.error.set(error.error?.mensaje || 'No se pudo completar la solicitud. Inténtalo nuevamente.');
      },
    });
  }
}
