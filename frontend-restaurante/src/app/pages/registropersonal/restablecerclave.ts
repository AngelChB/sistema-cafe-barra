import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs';
import { CuentaPersonal, Usuarioservice } from '../../services/usuarioservice';

@Component({
  selector: 'app-restablecerclave',
  imports: [ReactiveFormsModule],
  templateUrl: './restablecerclave.html',
  styleUrl: './restablecerclave.css',
})
export class Restablecerclave implements OnInit {
  private readonly usuarios = inject(Usuarioservice);
  private readonly destroyRef = inject(DestroyRef);
  private readonly cuentas = signal<CuentaPersonal[]>([]);

  protected readonly busqueda = signal('');
  protected readonly cuenta = signal<CuentaPersonal | null>(null);
  protected readonly cargando = signal(false);
  protected readonly guardando = signal(false);
  protected readonly errorLista = signal('');
  protected readonly error = signal('');
  protected readonly confirmacion = signal('');

  protected readonly formulario = inject(FormBuilder).nonNullable.group({
    clave: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
    repetir: ['', Validators.required],
  });

  protected readonly resultados = computed(() => {
    const consulta = this.busqueda().trim().toLowerCase();
    return this.cuentas().filter((cuenta) => cuenta.login.toLowerCase().includes(consulta));
  });

  ngOnInit(): void {
    this.cargar();
  }

  protected cargar(): void {
    this.errorLista.set('');
    this.cargando.set(true);
    this.usuarios.listarUsuarios()
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.cargando.set(false)))
      .subscribe({
        next: (cuentas) => this.cuentas.set(cuentas),
        error: () => this.errorLista.set('No se pudieron cargar las cuentas.'),
      });
  }

  protected seleccionar(cuenta: CuentaPersonal | null): void {
    if (this.guardando()) return;
    this.formulario.reset();
    this.error.set('');
    this.confirmacion.set('');
    this.cuenta.set(cuenta);
  }

  protected restablecer(): void {
    const cuenta = this.cuenta();
    if (!cuenta || this.guardando()) return;
    this.error.set('');
    const { clave, repetir } = this.formulario.getRawValue();
    if (this.formulario.invalid || !clave.trim()) {
      this.error.set('Escribe y confirma una contraseña de 8 a 72 caracteres.');
      return;
    }
    if (clave !== repetir) {
      this.error.set('Las contraseñas deben coincidir.');
      return;
    }

    this.guardando.set(true);
    this.usuarios.restablecerClave(cuenta.idusuario, clave)
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.guardando.set(false)))
      .subscribe({
        next: (actualizada) => {
          this.formulario.reset();
          this.cuenta.set(null);
          this.confirmacion.set(actualizada.login);
        },
        error: (error: HttpErrorResponse) => {
          if (error.status === 404) {
            this.seleccionarEliminada(cuenta.idusuario);
          } else {
            this.error.set(error.error?.mensaje || 'No se pudo restablecer la contraseña.');
          }
        },
      });
  }

  private seleccionarEliminada(idusuario: number): void {
    this.formulario.reset();
    this.cuenta.set(null);
    this.cuentas.update((cuentas) => cuentas.filter((cuenta) => cuenta.idusuario !== idusuario));
    this.errorLista.set('La cuenta ya no está disponible. Vuelve a cargar la lista.');
  }
}
