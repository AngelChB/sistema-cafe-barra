import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { finalize } from 'rxjs';
import { CuentaPersonal, Usuarioservice } from '../../services/usuarioservice';

@Component({
  selector: 'app-correopersonal',
  imports: [FormsModule],
  template: `
    <p>Asocia un correo a la cuenta. Su titular deberá confirmar el enlace antes de recuperar su contraseña.</p>
    <label for="correo-cuenta">Cuenta de personal</label>
    <select id="correo-cuenta" class="form-select mb-3" [disabled]="ocupado()"
      [ngModel]="id" (ngModelChange)="seleccionar($event)">
      <option [ngValue]="0">Selecciona una cuenta</option>
      @for (cuenta of cuentas(); track cuenta.idusuario) {
        <option [ngValue]="cuenta.idusuario">{{ cuenta.nombre }} ({{ cuenta.login }})</option>
      }
    </select>
    @if (id && cargado()) {
      <form (ngSubmit)="guardar()">
        <label for="correo-direccion">Correo de recuperación</label>
        <input id="correo-direccion" class="form-control mb-3" type="email" name="correo"
          [(ngModel)]="correo" [disabled]="ocupado()" maxlength="254" autocomplete="email" required />
        <p role="status">{{ verificado() && correo.trim().toLowerCase() === guardado()
          ? 'Correo verificado' : 'Pendiente de verificación' }}</p>
        <div class="d-flex flex-wrap gap-2 mb-3">
          <button class="btn btn-primary" type="submit" [disabled]="ocupado()">Guardar correo</button>
          <button class="btn btn-outline-secondary" type="button" (click)="verificar()"
            [disabled]="ocupado() || !guardado() || verificado() || correo.trim().toLowerCase() !== guardado()">
            Enviar verificación
          </button>
        </div>
      </form>
      <small>Si cambias la dirección, guarda antes de solicitar el enlace. Para consultar si fue verificada, vuelve a seleccionar la cuenta.</small>
    }
    @if (ocupado()) { <p role="status">Procesando…</p> }
    @if (aviso()) { <p class="alert alert-success mt-3" role="status">{{ aviso() }}</p> }
    @if (error()) { <p class="alert alert-danger mt-3" role="alert">{{ error() }}</p> }
  `,
})
export class Correopersonal implements OnInit {
  private readonly usuarios = inject(Usuarioservice);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly cuentas = signal<CuentaPersonal[]>([]);
  protected readonly ocupado = signal(false);
  protected readonly cargado = signal(false);
  protected readonly verificado = signal(false);
  protected readonly guardado = signal('');
  protected readonly aviso = signal('');
  protected readonly error = signal('');
  protected id = 0;
  protected correo = '';

  ngOnInit(): void {
    this.ocupado.set(true);
    this.usuarios.listarUsuarios().pipe(takeUntilDestroyed(this.destroyRef),
      finalize(() => this.ocupado.set(false))).subscribe({
      next: cuentas => this.cuentas.set(cuentas),
      error: () => this.error.set('No se pudieron cargar las cuentas. Vuelve a abrir esta sección.'),
    });
  }

  protected seleccionar(id: number): void {
    if (this.ocupado()) return;
    this.id = id;
    this.correo = '';
    this.cargado.set(false);
    this.aviso.set('');
    this.error.set('');
    if (!id) return;
    this.ocupado.set(true);
    this.usuarios.consultarCorreo(id).pipe(takeUntilDestroyed(this.destroyRef),
      finalize(() => this.ocupado.set(false))).subscribe({
      next: datos => {
        this.correo = datos.correo;
        this.guardado.set(datos.correo);
        this.verificado.set(datos.verificado);
        this.cargado.set(true);
      },
      error: e => this.error.set(e.error?.mensaje || 'No se pudo consultar el correo.'),
    });
  }

  protected guardar(): void {
    if (this.ocupado() || !this.id || !this.cargado()) return;
    this.ocupado.set(true);
    this.aviso.set('');
    this.error.set('');
    this.usuarios.guardarCorreo(this.id, this.correo).pipe(takeUntilDestroyed(this.destroyRef),
      finalize(() => this.ocupado.set(false))).subscribe({
      next: datos => {
        this.correo = datos.correo;
        this.guardado.set(datos.correo);
        this.verificado.set(datos.verificado);
        this.aviso.set(datos.verificado ? 'Correo guardado y verificado.' : 'Correo guardado. Solicita la verificación.');
      },
      error: e => this.error.set(e.error?.mensaje || 'No se pudo guardar el correo.'),
    });
  }

  protected verificar(): void {
    if (this.ocupado() || !this.id || !this.guardado() || this.verificado()
      || this.correo.trim().toLowerCase() !== this.guardado()) return;
    this.ocupado.set(true);
    this.aviso.set('');
    this.error.set('');
    this.usuarios.verificarCorreoCuenta(this.id).pipe(takeUntilDestroyed(this.destroyRef),
      finalize(() => this.ocupado.set(false))).subscribe({
      next: () => this.aviso.set('Solicitud recibida. Revisa la bandeja de entrada y spam. Si ya pediste un enlace, espera un minuto para reenviarlo.'),
      error: e => this.error.set(e.error?.mensaje || 'No se pudo solicitar la verificación.'),
    });
  }
}
