import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, Input, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NgbActiveModal } from '@ng-bootstrap/ng-bootstrap';
import {
  Observable,
  Subject,
  catchError,
  timer,
  finalize,
  map,
  of,
  switchMap,
  throwError,
} from 'rxjs';
import { ClientePedido, MesaPedido, NuevoCliente, NuevoPedido } from '../../models/Pedido';
import { ProductoSeleccionado } from '../../models/presentacion/ProductoSeleccionado';
import { Consultadniservice } from '../../services/consultadniservice';
import { Clienteservice } from '../../services/clienteservice';
import { Mesaservice } from '../../services/mesaservice';
import { Pedidoservice } from '../../services/pedidoservice';

@Component({
  selector: 'app-detallepedido',
  imports: [CommonModule],
  templateUrl: './detallepedido.html',
  styleUrl: './detallepedido.css',
})
export class Detallepedido implements OnInit {
  @Input() items: ProductoSeleccionado[] = [];
  @Input() totalArticulos = 0;
  @Input() totalPrecio = 0;
  @Input() idEstadoPendiente: number | null = null;

  public readonly fecha = new Date();
  public guardando = signal(false);
  public errorGuardado = signal<string | null>(null);
  public mesas = signal<MesaPedido[]>([]);
  public cargandoMesas = signal(true);
  public errorMesas = signal<string | null>(null);
  public mesaSeleccionada = signal<number | null>(null);
  public dni = signal('');
  public nombreCliente = signal('');
  public telefonoCliente = signal('');
  public clienteExistente = signal<ClientePedido | null>(null);
  public clienteNuevo = signal(false);
  public buscandoCliente = signal(false);
  public errorCliente = signal<string | null>(null);
  public avisoDni = signal('');

  public nombreIngresado = computed(() => this.nombreCliente().trim().length > 0);
  public telefonoIngresado = computed(() => this.telefonoCliente().trim().length > 0);
  public nombreRequerido = computed(
    () => this.clienteExistente() === null && (this.clienteNuevo() || this.telefonoIngresado()),
  );
  public mensajeCliente = computed(() => {
    const cliente = this.clienteExistente();

    if (cliente) {
      return `Cliente asociado: ${cliente.nombre?.trim() || 'Sin nombre'}.`;
    }

    if (this.buscandoCliente()) {
      return 'Buscando cliente...';
    }

    if (this.errorCliente()) {
      return '';
    }

    if (this.avisoDni()) return this.avisoDni();

    const dni = this.dni();
    const nombre = this.nombreIngresado();
    const telefono = this.telefonoIngresado();

    if (dni.length === 0) {
      if (!nombre && telefono) {
        return 'Ingresa el nombre del cliente para registrar el teléfono, o elimina el teléfono para continuar sin cliente.';
      }

      if (nombre) {
        return 'Se registrará un cliente nuevo sin DNI.';
      }

      return 'Opcional: nombre, DNI o teléfono. Si dejas todo vacío, el pedido será sin cliente.';
    }

    if (dni.length < 8) {
      return 'El DNI debe tener exactamente 8 dígitos.';
    }

    if (this.clienteNuevo()) {
      return nombre
        ? 'Se registrará un cliente nuevo con este DNI.'
        : 'DNI no registrado. Completa el nombre para registrar un cliente nuevo.';
    }

    return '';
  });

  private dniSubject = new Subject<string>();
  private destroyRef = inject(DestroyRef);
  private pedidoservice = inject(Pedidoservice);
  private mesaservice = inject(Mesaservice);
  private clienteservice = inject(Clienteservice);
  private consultadni = inject(Consultadniservice);
  private modal = inject(NgbActiveModal);

  constructor() {
    this.dniSubject.pipe(
      switchMap((dni) => {
        if (dni.length !== 8) return of(null);
        return timer(350).pipe(
          switchMap(() => this.consultadni.consultar(dni)),
          catchError(() => of({ dni, nombre: null, idcliente: null, telefono: null,
            mensaje: 'No se pudo consultar el DNI. Escribe el nombre manualmente.' })),
          finalize(() => { if (this.dni() === dni) this.buscandoCliente.set(false); }),
        );
      }),
      takeUntilDestroyed(this.destroyRef),
    ).subscribe((resultado) => {
      if (!resultado || resultado.dni !== this.dni()) return;
      const existente: ClientePedido | null = resultado.idcliente != null ? {
        idcliente: resultado.idcliente, dni: resultado.dni,
        nombre: resultado.nombre, telefono: resultado.telefono,
      } : null;
      this.clienteExistente.set(existente);
      this.clienteNuevo.set(existente === null);
      this.nombreCliente.set(resultado.nombre ?? '');
      this.telefonoCliente.set(resultado.telefono ?? '');
      this.avisoDni.set(resultado.mensaje);
      this.errorCliente.set(null);
    });
  }

  public get mesaSeleccionadaValida(): boolean {
    const idmesa = this.mesaSeleccionada();

    if (idmesa === null) {
      return false;
    }

    return this.mesas().some((mesa) => mesa.idmesa === idmesa);
  }

  public get clienteListo(): boolean {
    if (this.buscandoCliente()) {
      return false;
    }

    if (this.clienteExistente() !== null) {
      return true;
    }

    const dni = this.dni();

    if (dni === '') {
      return this.nombreIngresado() || !this.telefonoIngresado();
    }

    if (!/^\d{8}$/.test(dni)) {
      return false;
    }

    if (this.errorCliente() !== null) {
      return false;
    }

    if (this.clienteNuevo()) {
      return this.nombreIngresado() && this.nombreCliente().trim().length <= 45;
    }

    return false;
  }

  public get puedeConfirmar(): boolean {
    return (
      this.items.length > 0 &&
      this.idEstadoPendiente !== null &&
      !this.guardando() &&
      !this.cargandoMesas() &&
      this.errorMesas() === null &&
      this.mesaSeleccionadaValida &&
      this.clienteListo
    );
  }

  public ngOnInit(): void {
    this.cargarMesas();
  }

  public esMesaLibre(mesa: MesaPedido): boolean {
    return (mesa.estado ?? '').trim().toUpperCase() === 'LIBRE';
  }

  public seleccionarMesa(evento: Event) {
    const select = evento.target as HTMLSelectElement;
    const idmesa = Number(select.value);
    const mesa = this.mesas().find((item) => item.idmesa === idmesa);

    if (!mesa) {
      select.value = '';
      this.mesaSeleccionada.set(null);
      return;
    }

    this.mesaSeleccionada.set(mesa.idmesa);
  }

  public actualizarDni(evento: Event) {
    const input = evento.target as HTMLInputElement;
    const dni = input.value.replace(/\D/g, '').slice(0, 8);
    const dniAnterior = this.dni();

    if (input.value !== dni) {
      input.value = dni;
    }

    if (dni === dniAnterior) {
      return;
    }

    this.dni.set(dni);
    this.limpiarCliente();
    this.errorGuardado.set(null);
    this.buscandoCliente.set(dni.length === 8);
    this.dniSubject.next(dni);
  }

  public actualizarNombreCliente(evento: Event) {
    const input = evento.target as HTMLInputElement;
    this.nombreCliente.set(input.value);

    if (this.dni().length === 0 || this.clienteNuevo()) {
      this.errorCliente.set(null);
    }

    this.errorGuardado.set(null);
  }

  public actualizarTelefonoCliente(evento: Event) {
    const input = evento.target as HTMLInputElement;
    this.telefonoCliente.set(input.value);

    if (this.dni().length === 0 || this.clienteNuevo()) {
      this.errorCliente.set(null);
    }

    this.errorGuardado.set(null);
  }

  private limpiarCliente() {
    this.avisoDni.set('');
    this.clienteExistente.set(null);
    this.clienteNuevo.set(false);
    this.errorCliente.set(null);
    this.nombreCliente.set('');
    this.telefonoCliente.set('');
  }

  private cargarMesas() {
    this.cargandoMesas.set(true);
    this.errorMesas.set(null);

    this.mesaservice
      .listarmesas()
      .pipe(finalize(() => this.cargandoMesas.set(false)))
      .subscribe({
        next: (mesas) => {
          const ordenadas = [...(mesas ?? [])].sort((a, b) => a.numero - b.numero);
          const idSeleccionado = this.mesaSeleccionada();

          this.mesas.set(ordenadas);

          if (
            idSeleccionado !== null &&
            !ordenadas.some((mesa) => mesa.idmesa === idSeleccionado)
          ) {
            this.mesaSeleccionada.set(null);
          }
        },
        error: () => {
          this.mesas.set([]);
          this.mesaSeleccionada.set(null);
          this.errorMesas.set('No se pudieron cargar las mesas. Inténtalo nuevamente.');
        },
      });
  }

  public cerrar() {
    if (this.guardando()) {
      return;
    }

    this.modal.dismiss('cerrar');
  }

  public cancelar() {
    if (this.guardando()) {
      return;
    }

    this.modal.dismiss('cancelar');
  }

  public confirmar() {
    if (this.guardando() || this.cargandoMesas() || this.errorMesas() !== null) {
      return;
    }

    if (this.items.length === 0) {
      return;
    }

    if (!this.mesaSeleccionadaValida) {
      this.errorGuardado.set('Selecciona una mesa para registrar el pedido.');
      return;
    }

    if (!this.clienteListo) {
      if (this.dni().length > 0 && this.dni().length < 8) {
        this.errorGuardado.set('Completa los 8 dígitos del DNI o límpialo para continuar.');
      } else if (this.dni() === '' && this.telefonoIngresado() && !this.nombreIngresado()) {
        this.errorGuardado.set(
          'Ingresa el nombre del cliente o elimina el teléfono para registrar el pedido sin cliente.',
        );
      } else if (this.clienteNuevo() && !this.nombreIngresado()) {
        this.errorGuardado.set('Completa el nombre del cliente.');
      } else if (this.errorCliente()) {
        this.errorGuardado.set('Corrige la búsqueda del DNI antes de continuar.');
      } else {
        this.errorGuardado.set(
          'Completa o corrige los datos del cliente antes de registrar el pedido.',
        );
      }

      return;
    }

    const idEstadoPendiente = this.idEstadoPendiente;
    const idMesa = this.mesaSeleccionada();

    if (idEstadoPendiente === null) {
      this.errorGuardado.set('No se encontró el estado PENDIENTE para registrar el pedido.');
      return;
    }

    if (idMesa === null) {
      this.errorGuardado.set('Selecciona una mesa para registrar el pedido.');
      return;
    }

    this.errorGuardado.set(null);
    this.errorCliente.set(null);
    this.guardando.set(true);

    this.obtenerClienteParaPedido()
      .pipe(
        switchMap((cliente) => {
          const pedido: NuevoPedido = {
            cliente: cliente ? { idcliente: cliente.idcliente } : null,
            mesa: { idmesa: idMesa },
            estado: { idestado: idEstadoPendiente },
            origenPedido: 'MESERO',
            detalles: this.items.map((item) => ({
              producto: { idproducto: item.producto.idproducto },
              cantidad: item.cantidad,
            })),
          };

          return this.pedidoservice.crearpedido(pedido);
        }),
        finalize(() => this.guardando.set(false)),
      )
      .subscribe({
        next: (pedidoGuardado) => this.modal.close(pedidoGuardado),
        error: () => {
          if (!this.errorCliente()) {
            this.errorGuardado.set('No se pudo registrar el pedido. Inténtalo nuevamente.');
          }
        },
      });
  }

  private obtenerClienteParaPedido(): Observable<ClientePedido | null> {
    const clienteExistente = this.clienteExistente();

    if (clienteExistente) {
      return of(clienteExistente);
    }

    const nuevoCliente = this.obtenerDatosNuevoCliente();

    if (!nuevoCliente) {
      return of(null);
    }

    return this.clienteservice.crearcliente(nuevoCliente).pipe(
      map((clienteCreado) => {
        this.clienteExistente.set(clienteCreado);
        this.clienteNuevo.set(false);
        this.nombreCliente.set(clienteCreado.nombre?.trim() ?? nuevoCliente.nombre);
        this.telefonoCliente.set(clienteCreado.telefono?.trim() ?? nuevoCliente.telefono ?? '');
        this.errorCliente.set(null);

        return clienteCreado;
      }),
      catchError((error: HttpErrorResponse) => {
        const dni = nuevoCliente.dni;

        if (error.status === 409 && dni) {
          return this.clienteservice.buscarPorDni(dni).pipe(
            map((clienteEncontrado) => {
              this.clienteExistente.set(clienteEncontrado);
              this.clienteNuevo.set(false);
              this.nombreCliente.set(clienteEncontrado.nombre?.trim() ?? nuevoCliente.nombre);
              this.telefonoCliente.set(clienteEncontrado.telefono?.trim() ?? '');
              this.errorCliente.set(null);

              return clienteEncontrado;
            }),
            catchError(() => {
              this.errorCliente.set('El DNI ya está registrado. Vuelve a buscar el DNI.');
              return throwError(() => error);
            }),
          );
        }

        const mensaje =
          error.status === 400
            ? (error.error?.mensaje ?? 'Los datos del cliente no son válidos.')
            : 'No se pudo registrar el cliente. Inténtalo nuevamente.';

        this.errorCliente.set(mensaje);

        return throwError(() => error);
      }),
    );
  }

  private obtenerDatosNuevoCliente(): NuevoCliente | null {
    const nombre = this.nombreCliente().trim();

    if (!nombre) {
      return null;
    }

    const dni = this.dni();

    if (dni.length > 0 && !this.clienteNuevo()) {
      return null;
    }

    return {
      nombre,
      dni: dni || null,
      telefono: this.telefonoCliente().trim() || null,
    };
  }

  public formatearPrecio(valor: number): string {
    return `S/ ${Number(valor ?? 0).toFixed(2)}`;
  }

  public formatearFecha(): string {
    const meses = [
      'ene',
      'feb',
      'mar',
      'abr',
      'may',
      'jun',
      'jul',
      'ago',
      'sep',
      'oct',
      'nov',
      'dic',
    ];
    const dia = String(this.fecha.getDate()).padStart(2, '0');
    const mes = meses[this.fecha.getMonth()];

    return `${dia} ${mes} ${this.fecha.getFullYear()}`;
  }

  public formatearHora(): string {
    const horas = this.fecha.getHours();
    const minutos = String(this.fecha.getMinutes()).padStart(2, '0');
    const hora12 = horas % 12 || 12;
    const sufijo = horas >= 12 ? 'p.m.' : 'a.m.';

    return `${hora12}:${minutos} ${sufijo}`;
  }
}
