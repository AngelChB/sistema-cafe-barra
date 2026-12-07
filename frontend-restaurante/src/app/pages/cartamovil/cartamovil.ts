import { appsettings } from '../../configuracion/appsettings';
import { CurrencyPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { catchError, finalize, map, of, switchMap, timer } from 'rxjs';
import { Consultadniservice } from '../../services/consultadniservice';
import { CuentaMesaPublica, Pedidosqrservice } from '../../services/pedidosqrservice';
import { Producto } from '../../models/Producto';
import { rutaFotoProducto } from '../../services/productoservice';

interface Carta {
  mesa: number;
  productos: Producto[];
  cuenta?: CuentaMesaPublica;
}

@Component({
  imports: [CurrencyPipe, ReactiveFormsModule, RouterLink],
  templateUrl: './cartamovil.html',
  styleUrl: './cartamovil.css',
})
export class Cartamovil {
  private readonly http = inject(HttpClient);
  private readonly ruta = inject(ActivatedRoute);
  private readonly consultadni = inject(Consultadniservice);
  private readonly pedidosqr = inject(Pedidosqrservice);
  protected readonly buscandoDni = signal(false);
  protected readonly avisoDni = signal('');
  private nombreAutocompletado = '';
  protected readonly clienteRegistrado = signal(false);
  protected readonly revisandoCuenta = signal(false);
  private readonly cuentaMesa = signal<number | null>(null);

  protected readonly carta = signal<Carta | null>(null);
  protected readonly cargando = signal(true);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly error = signal('');
  protected readonly errorEnvio = signal('');
  protected readonly enviando = signal(false);
  protected readonly codigo = signal('');
  protected readonly enlaceSeguimiento = signal('');
  protected readonly paso = signal<'carta' | 'revision' | 'resumen'>('carta');
  protected readonly busqueda = signal('');
  protected readonly categoria = signal<number | null>(null);
  protected readonly cantidades = signal<Record<number, number>>({});
  protected readonly cliente = new FormGroup({
    nombre: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.pattern(/.*\S.*/), Validators.maxLength(45)] }),
    dni: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.pattern('[0-9]{8}')] }),
    notas: new FormControl('', { nonNullable: true, validators: [Validators.maxLength(255)] }),
  });
  protected readonly categorias = computed(() => [...new Map(
    this.carta()?.productos.map(({ categoria }) => [categoria.idcategoria, categoria]) ?? [],
  ).values()].sort((a, b) => a.nombre.localeCompare(b.nombre, 'es')));
  protected readonly visibles = computed(() => {
    const texto = this.busqueda().trim().toLocaleLowerCase('es');
    const categoria = this.categoria();
    return this.carta()?.productos.filter((producto) =>
      (categoria === null || producto.categoria.idcategoria === categoria)
      && producto.nombre.toLocaleLowerCase('es').includes(texto),
    ) ?? [];
  });
  protected readonly seleccion = computed(() => (this.carta()?.productos ?? [])
    .map((producto) => ({ producto, cantidad: this.cantidades()[producto.idproducto] ?? 0 }))
    .filter(({ cantidad }) => cantidad > 0));
  protected readonly articulos = computed(() => this.seleccion().reduce((suma, linea) => suma + linea.cantidad, 0));
  protected readonly total = computed(() => this.seleccion()
    .reduce((suma, { producto, cantidad }) => suma + Math.round(producto.precio * 100) * cantidad, 0) / 100);

  constructor() {
    this.cliente.controls.dni.valueChanges.pipe(
      switchMap((valor) => {
        const dni = valor.replace(/\D/g, '').slice(0, 8);
        if (valor !== dni) this.cliente.controls.dni.setValue(dni, { emitEvent: false });
        const nombre = this.cliente.controls.nombre;
        if (this.nombreAutocompletado && nombre.value === this.nombreAutocompletado) nombre.setValue('');
        this.nombreAutocompletado = '';
        this.avisoDni.set('');
        this.buscandoDni.set(false);
        const mesa = this.carta()?.mesa;
        if (this.clienteRegistrado() || dni.length !== 8 || mesa === undefined) return of(null);
        this.buscandoDni.set(true);
        return timer(350).pipe(
          switchMap(() => this.consultadni.consultar(dni, mesa)),
          catchError(() => of({ dni, nombre: null,
            mensaje: 'No se pudo consultar el DNI. Escribe tu nombre manualmente.' })),
          finalize(() => { if (this.cliente.controls.dni.value === dni) this.buscandoDni.set(false); }),
        );
      }),
      takeUntilDestroyed(),
    ).subscribe((resultado) => {
      if (this.clienteRegistrado() || !resultado || resultado.dni !== this.cliente.controls.dni.value) return;
      if (resultado.nombre) {
        this.cliente.controls.nombre.setValue(resultado.nombre);
        this.nombreAutocompletado = resultado.nombre;
      }
      this.avisoDni.set(resultado.mensaje);
    });
    this.ruta.paramMap.pipe(
      switchMap((params) => {
        this.cargando.set(true);
        this.carta.set(null);
        this.aplicarCuenta({ cuenta: null, clienteRegistrado: false });
        this.error.set('');
        this.reiniciar();
        this.busqueda.set('');
        this.categoria.set(null);
        const mesa = params.get('mesa') ?? '';
        if (!/^[1-9][0-9]{0,9}$/.test(mesa) || Number(mesa) > 2147483647) {
          return of({ carta: null, error: 'El código de mesa no es válido.' });
        }
        return this.http.get<Carta>(appsettings.apiurl + 'carta-publica/' + mesa).pipe(
          map((carta) => ({ carta: { ...carta, productos: carta.productos.map(producto => ({ ...producto, urlimg: rutaFotoProducto(producto.urlimg) })) }, error: '' })),
          catchError((error) => of({
            carta: null,
            error: error.status === 404 ? 'La mesa no existe. Revisa el QR.' : 'No se pudo cargar la carta. Recarga para volver a intentarlo.',
          })),
        );
      }),
      takeUntilDestroyed(),
    ).subscribe(({ carta, error }) => {
      this.carta.set(carta);
      this.aplicarCuenta(carta?.cuenta ?? { cuenta: null, clienteRegistrado: false });
      this.error.set(error);
      this.cargando.set(false);
    });
  }

  protected alternarSeleccion(id: number): void {
    this.cantidades.update((cantidades) => ({
      ...cantidades,
      [id]: cantidades[id] ? 0 : 1,
    }));
  }

  protected cambiarCantidad(id: number, cambio: number): void {
    this.cantidades.update((cantidades) => ({
      ...cantidades,
      [id]: Math.max(0, (cantidades[id] ?? 0) + cambio),
    }));
  }

  protected revisar(): void {
    const carta=this.carta();
    if(!carta || !this.articulos() || this.revisandoCuenta()) return;
    this.revisandoCuenta.set(true);
    this.errorEnvio.set('');
    this.pedidosqr.consultarCuenta(carta.mesa).pipe(
      takeUntilDestroyed(this.destroyRef), finalize(()=>this.revisandoCuenta.set(false)),
    ).subscribe({
      next: cuenta=>{ if(this.carta()===carta) { this.aplicarCuenta(cuenta); this.irA('revision'); } },
      error: ()=>this.errorEnvio.set('No se pudo consultar la cuenta de la mesa. Vuelve a intentar.'),
    });
  }

  protected confirmar(): void {
    this.cliente.markAllAsTouched();
    const carta = this.carta();
    if (!carta || !this.cliente.valid || !this.articulos() || this.enviando() || this.buscandoDni()) return;
    const datos = {
      ...this.cliente.getRawValue(),
      cuenta: this.cuentaMesa(),
      productos: this.seleccion().map(({ producto, cantidad }) => ({ idproducto: producto.idproducto, cantidad })),
    };
    this.errorEnvio.set('');
    this.enviando.set(true);
    this.pedidosqr.enviar(carta.mesa, datos).pipe(
      takeUntilDestroyed(this.destroyRef),
      finalize(() => this.enviando.set(false)),
    ).subscribe({
      next: ({ idpedido }) => {
        if (this.carta() !== carta) return;
        this.codigo.set('#P' + String(idpedido).padStart(5, '0'));
        this.enlaceSeguimiento.set('/carta/' + carta.mesa + '/pedido/' + idpedido);
        this.cliente.reset();
        this.aplicarCuenta({cuenta:this.cuentaMesa() ?? idpedido,clienteRegistrado:true});
        this.irA('resumen');
      },
      error: (error) => {
        if (this.carta() === carta) {
          this.errorEnvio.set(error.error?.mensaje ?? 'No se pudo verificar el envío. Consulta con el mesero antes de reenviar.');
          this.pedidosqr.consultarCuenta(carta.mesa).pipe(takeUntilDestroyed(this.destroyRef),catchError(()=>of(null)))
            .subscribe(cuenta=>{ if(cuenta && this.carta()===carta) this.aplicarCuenta(cuenta); });
        }
      },
    });
  }

  private aplicarCuenta(cuenta: CuentaMesaPublica): void {
    const anterior=this.cuentaMesa();
    this.cuentaMesa.set(cuenta.cuenta);
    this.clienteRegistrado.set(cuenta.clienteRegistrado);
    const {nombre,dni}=this.cliente.controls;
    nombre.setValidators(cuenta.clienteRegistrado ? [] : [Validators.required,Validators.pattern(/.*\S.*/),Validators.maxLength(45)]);
    dni.setValidators(cuenta.clienteRegistrado ? [] : [Validators.required,Validators.pattern('[0-9]{8}')]);
    if(cuenta.clienteRegistrado || anterior!==cuenta.cuenta) {
      nombre.setValue('',{emitEvent:false}); dni.setValue('',{emitEvent:false});
      this.nombreAutocompletado=''; this.avisoDni.set(''); this.buscandoDni.set(false);
    }
    nombre.updateValueAndValidity({emitEvent:false}); dni.updateValueAndValidity({emitEvent:false});
  }

  protected seguirPidiendo(): void {
    this.pedidosqr.nuevoPedido();
    this.reiniciar();
  }

  protected reiniciar(): void {
    this.cantidades.set({});
    this.codigo.set('');
    this.enlaceSeguimiento.set('');
    this.errorEnvio.set('');
    this.cliente.reset();
    this.irA('carta');
  }

  protected irA(paso: 'carta' | 'revision' | 'resumen'): void {
    this.paso.set(paso);
    window.scrollTo(0, 0);
  }
}

