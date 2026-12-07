import { CurrencyPipe } from '@angular/common';
import { Component, DestroyRef, Input, OnChanges, computed, inject, output, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { EMPTY, Subject, catchError, exhaustMap, finalize, from, map, merge, of, startWith, switchMap, timer } from 'rxjs';
import { EstadoIzipay, Izipayservice, ResultadoIzipay } from '../../services/izipayservice';
import { PagoCobranzaConfirmado } from '../../models/PedidoCobranza';

@Component({
  selector: 'app-pago-izipay',
  imports: [CurrencyPipe, ReactiveFormsModule],
  templateUrl: './pagoizipay.html',
  styleUrl: './pagoizipay.css',
})
export class Pagoizipay implements OnChanges {
  @Input({required: true}) idpedido!: number;
  @Input() mesa?: number;
  private readonly tipoMixto = signal(false);
  @Input() set mixto(valor: boolean) { this.tipoMixto.set(valor); this.efectivoConfirmado.set(false); }
  get mixto() { return this.tipoMixto(); }
  readonly efectivo = signal('');
  readonly recibido = signal('');
  readonly efectivoConfirmado = signal(false);
  private centimos(texto: string): number | null {
    if (!/^[0-9]+(?:[.,][0-9]{1,2})?$/.test(texto.trim())) return null;
    const valor=Math.round(Number(texto.replace(',','.'))*100);
    return Number.isSafeInteger(valor) ? valor : null;
  }
  readonly reparto = computed(() => {
    if (!this.mixto) return null;
    const efectivo=this.centimos(this.efectivo()),recibido=this.centimos(this.recibido());
    const total=Math.round((this.estado()?.total ?? 0)*100);
    if (efectivo==null || recibido==null || efectivo<=0 || efectivo>=total || recibido<efectivo || recibido>9999999999) return null;
    return {efectivo:efectivo/100,recibido:recibido/100,izipay:(total-efectivo)/100,vuelto:(recibido-efectivo)/100};
  });
  readonly mixtoValido = computed(() => !this.mixto || (this.mesa==null && this.reparto()!=null && this.efectivoConfirmado()));
  readonly confirmado = output<PagoCobranzaConfirmado>();
  private readonly servicio = inject(Izipayservice);
  private readonly destroy = inject(DestroyRef);
  private readonly cambios = new Subject<void>();
  private readonly refrescar = new Subject<void>();
  private emitido = '';
  readonly estado = signal<EstadoIzipay | null>(null);
  readonly cargando = signal(true);
  readonly trabajando = signal(false);
  readonly error = signal('');
  readonly reutilizados = signal<string[]>([]);
  readonly pendiente = computed(() => ['CREANDO', 'PENDIENTE'].includes(this.estado()?.estado ?? ''));
  readonly puedePagar = computed(() => this.estado()?.disponible && !this.pendiente()
    && ['ENTREGADO','RECHAZADO','ERROR'].includes(this.estado()?.estado ?? ''));
  readonly formulario = inject(FormBuilder).nonNullable.group({
    firstName: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(50)]],
    lastName: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(50)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(50)]],
    phoneNumber: ['', [Validators.required, Validators.pattern('[0-9]{7,15}')]],
    document: ['', [Validators.required, Validators.pattern('[0-9]{8}')]],
    street: ['', [Validators.required, Validators.minLength(5), Validators.maxLength(40)]],
    city: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(25)]],
    state: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(25)]],
    postalCode: ['', [Validators.required, Validators.pattern('[0-9]{5}')]],
  });

  constructor() {
    this.cambios.pipe(startWith(undefined), switchMap(() => {
      this.estado.set(null); this.formulario.reset(); this.reutilizados.set([]); this.emitido = ''; this.cargando.set(true); this.error.set('');
      if (!Number.isInteger(this.idpedido) || this.idpedido < 1) return EMPTY;
      const url = this.url();
      return merge(timer(0, 5000), this.refrescar).pipe(
        exhaustMap(() => {
          if (this.estado() && !this.pendiente()) return EMPTY;
          return this.servicio.estado(url).pipe(map(estado => ({estado, error: ''})),
            catchError(() => of({estado: null, error: 'No se pudo consultar el pago. Vuelve a abrir esta página o consulta con Caja.'})));
        }),
      );
    }), takeUntilDestroyed()).subscribe(({estado, error}) => {
      this.cargando.set(false);
      if (estado) this.recibir(estado);
      if (error) this.error.set(error);
    });
  }
  ngOnChanges() { this.cambios.next(); }
  private url() { return this.servicio.url(this.idpedido, this.mesa); }
  private recibir(estado: EstadoIzipay) {
    this.estado.set(estado);
    if (this.mixto && (estado.efectivo ?? 0)>0 && !this.efectivo() && !this.recibido()) {
      this.efectivo.set(String(estado.efectivo));
      this.recibido.set(String(Math.round(((estado.efectivo ?? 0)+(estado.vuelto ?? 0))*100)/100));
      this.efectivoConfirmado.set(false);
    }
    for (const campo of ['document', 'phoneNumber'] as const) {
      const valor = estado.facturacion?.[campo];
      const control = this.formulario.controls[campo];
      if (!estado.demo && valor && control.pristine && !control.value) {
        control.setValue(valor);
        if (control.valid) this.reutilizados.update(campos => [...new Set([...campos, campo])]);
      }
    }
    if (estado.pago) {
      const clave = `${estado.idpedido}/${estado.pago.idpago}`;
      if (this.emitido !== clave) { this.emitido = clave; this.confirmado.emit(estado.pago); this.formulario.reset(); }
    }
  }

  pagar() {
    const estado = this.estado();
    if (!estado || !this.puedePagar() || this.trabajando() || !this.mixtoValido()) return;
    if (!estado.demo) {
      this.formulario.markAllAsTouched();
      if (this.formulario.invalid) return;
      if (Object.values(this.formulario.getRawValue()).some(valor => !valor.trim())) {
        this.error.set('Completa los datos del titular.'); return;
      }
    }
    const datos = estado.demo ? {} : {...this.formulario.getRawValue(), country: 'PE', documentType: 'DNI'};
    const url = this.url();
    this.trabajando.set(true); this.error.set('');
    const sdk = estado.sandbox ? 'https://sandbox-checkout.izipay.pe/payments/v1/js/index.js'
      : 'https://checkout.izipay.pe/payments/v1/js/index.js';
    from(this.servicio.cargarSdk(sdk)).pipe(
      switchMap(() => {
        const reparto=this.reparto();
        return this.mixto && reparto ? this.servicio.iniciar(url,estado.total,
          {efectivo:reparto.efectivo,recibido:reparto.recibido,efectivoConfirmado:true}) : this.servicio.iniciar(url,estado.total);
      }),
      takeUntilDestroyed(this.destroy), finalize(() => this.trabajando.set(false)),
    ).subscribe({
      next: sesion => {
        if (this.url() !== url) return;
        this.estado.set({...estado, estado: 'PENDIENTE', efectivo:this.reparto()?.efectivo ?? 0, montoIzipay:this.reparto()?.izipay ?? estado.total, vuelto:this.reparto()?.vuelto ?? 0});
        try {
          this.servicio.abrir(sesion, datos, resultado => this.resultado(url, resultado));
        } catch {
          this.error.set('No se pudo abrir el formulario. Verifica el estado antes de iniciar otro pago.');
        }
      },
      error: error => {
        this.error.set(error.error?.mensaje ?? error.error?.detail ?? 'No se pudo iniciar el pago. Revisa su estado antes de reintentar.');
        this.estado.set(null); this.refrescar.next();
      },
    });
  }

  private resultado(url: string, valor: unknown) {
    if (this.destroy.destroyed || this.url() !== url) return;
    if (this.estado()?.demo) { this.verificar(); return; }
    if (!valor || typeof valor !== 'object' || !('payloadHttp' in valor) || !('signature' in valor)
        || typeof valor.payloadHttp !== 'string' || typeof valor.signature !== 'string') {
      this.error.set('El formulario se cerró sin una confirmación verificable. Comprueba el pago antes de reintentar.');
      return;
    }
    const datos: ResultadoIzipay = {payloadHttp: valor.payloadHttp, signature: valor.signature};
    if ('transactionId' in valor && typeof valor.transactionId === 'string') datos.transactionId = valor.transactionId;
    this.trabajando.set(true);
    this.servicio.resultado(url, datos).pipe(takeUntilDestroyed(this.destroy), finalize(() => this.trabajando.set(false))).subscribe({
      next: estado => { this.error.set(''); this.recibir(estado); },
      error: () => this.error.set('Estamos verificando el resultado. Pulsa Comprobar pago o consulta con Caja; evita un segundo cobro.'),
    });
  }

  verificar() {
    if (this.trabajando()) return;
    this.trabajando.set(true); this.error.set('');
    this.servicio.verificar(this.url()).pipe(takeUntilDestroyed(this.destroy), finalize(() => this.trabajando.set(false))).subscribe({
      next: estado => { this.error.set(''); this.recibir(estado); },
      error: error => this.error.set(error.error?.mensaje ?? error.error?.detail ?? 'Todavía no se pudo confirmar el resultado. Revisa la operación con Caja antes de pagar otra vez.'),
    });
  }
}
