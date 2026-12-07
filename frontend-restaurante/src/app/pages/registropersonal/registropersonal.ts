import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs';
import { Restablecerclave } from './restablecerclave';
import { Correopersonal } from './correopersonal';
import { RolPersonal, Usuarioservice } from '../../services/usuarioservice';

@Component({
  selector: 'app-registropersonal',
  imports: [ReactiveFormsModule, Restablecerclave, Correopersonal],
  templateUrl: './registropersonal.html',
  styleUrl: './registropersonal.css',
})
export class Registropersonal implements OnInit {
  protected readonly vista = signal<'registro' | 'clave' | 'correo'>('registro');

  private readonly usuarios = inject(Usuarioservice);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly formulario = inject(FormBuilder).nonNullable.group({
    nombre: ['', [Validators.required, Validators.pattern(/^(?=.{2,45}$)\S(?:.*\S)?$/)]],
    login: ['', [Validators.required, Validators.pattern(/^[a-zA-Z0-9._-]{4,45}$/)]],
    clave: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
    confirmacion: ['', Validators.required],
  });

  protected readonly roles = signal<RolPersonal[]>([]);
  protected readonly seleccion = signal<number[]>([]);
  protected readonly cargando = signal(false);
  protected readonly guardando = signal(false);
  protected readonly errorRoles = signal('');
  protected readonly error = signal('');
  protected readonly creado = signal('');

  protected cambiarVista(vista: 'registro' | 'clave' | 'correo'): void {
    if (this.vista() === vista) return;
    this.formulario.controls.clave.reset();
    this.formulario.controls.confirmacion.reset();
    this.vista.set(vista);
  }

  ngOnInit(): void {
    this.cargarRoles();
  }

  protected cargarRoles(): void {
    if (this.cargando()) return;
    this.errorRoles.set('');
    this.cargando.set(true);
    this.usuarios.listarRoles()
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.cargando.set(false)))
      .subscribe({
        next: (roles) => this.roles.set(roles),
        error: () => this.errorRoles.set('No se pudieron cargar los roles.'),
      });
  }

  protected agregarRol(selector: HTMLSelectElement): void {
    const idrol = Number(selector.value);
    if (this.roles().some((rol) => rol.idrol === idrol) && !this.seleccion().includes(idrol)) {
      this.seleccion.update((roles) => [...roles, idrol]);
    }
    selector.value = '';
  }

  protected quitarRol(idrol: number): void {
    this.seleccion.update((roles) => roles.filter((id) => id !== idrol));
  }

  protected registrar(): void {
    if (this.guardando() || this.cargando() || this.errorRoles()) return;
    this.error.set('');
    this.creado.set('');
    const { nombre, login, clave, confirmacion } = this.formulario.getRawValue();
    this.formulario.controls.nombre.setValue(nombre.trim());
    this.formulario.controls.login.setValue(login.trim());

    if (this.formulario.invalid || !clave.trim()) {
      this.error.set('Revisa el nombre, el usuario y la longitud de la contraseña.');
      return;
    }
    if (clave !== confirmacion) {
      this.error.set('Las contraseñas deben coincidir.');
      return;
    }
    const idroles = this.seleccion();
    if (!idroles.length) {
      this.error.set('Selecciona al menos un rol para el personal.');
      return;
    }

    this.guardando.set(true);
    this.usuarios.registrar({ nombre: nombre.trim(), login: login.trim(), clave, idroles })
      .pipe(takeUntilDestroyed(this.destroyRef), finalize(() => this.guardando.set(false)))
      .subscribe({
        next: (cuenta) => {
          this.formulario.reset();
          this.seleccion.set([]);
          this.creado.set(cuenta.login);
        },
        error: (error: HttpErrorResponse) => {
          this.error.set(error.error?.mensaje || 'No se pudo registrar la cuenta.');
        },
      });
  }
}
