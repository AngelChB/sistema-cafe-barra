import { CommonModule } from '@angular/common';
import { Component, computed, inject, signal, DestroyRef } from '@angular/core';
import { finalize, forkJoin, timer } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { EstadoPedido } from '../../models/EstadoPedido';
import { Pedido } from '../../models/Pedido';
import { PedidoConEstado } from '../../models/presentacion/PedidoConEstado';
import { Pedidoservice } from '../../services/pedidoservice';

function normalizarTexto(valor: string | null | undefined): string {
  return (valor ?? '')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .trim()
    .toLowerCase();
}

function normalizarEstado(valor: string | null | undefined): string {
  return normalizarTexto(valor).replace(/\s+/g, '_').toUpperCase();
}

@Component({
  selector: 'app-principalcocina',
  imports: [CommonModule],
  templateUrl: './principalcocina.html',
  styleUrl: './principalcocina.css',
})
export class Principalcocina {
  private pedidoservice = inject(Pedidoservice);

  private readonly destroy = inject(DestroyRef);
  public pausados = signal<number[]>([]);
  public pedidos = signal<Pedido[]>([]);
  public estados = signal<EstadoPedido[]>([]);
  public busqueda = signal('');
  public mesaSeleccionada = signal(0);
  public tipoSeleccionado = signal('');
  public cargando = signal(true);
  public error = signal(false);
  public actualizando = signal<number | null>(null);
  public errorOperacion = signal<string | null>(null);

  private estadosPorId = computed(() => {
    const mapa = new Map<number, string>();

    for (const estado of this.estados()) {
      if (estado.idestado != null && estado.nombre) {
        mapa.set(estado.idestado, estado.nombre);
      }
    }

    return mapa;
  });

  private pedidosConEstado = computed<PedidoConEstado[]>(() => {
    const estadosPorId = this.estadosPorId();

    return this.pedidos().map((pedido) => {
      const estado = pedido.estado;
      const nombreEstado =
        estado?.idestado != null
          ? (estadosPorId.get(estado.idestado) ?? estado.nombre)
          : estado?.nombre;

      return {
        pedido,
        estado: normalizarEstado(nombreEstado),
      };
    });
  });

  public pedidosFiltrados = computed<PedidoConEstado[]>(() => {
    const termino = normalizarTexto(this.busqueda());
    const mesa = this.mesaSeleccionada();
    const tipo = this.tipoSeleccionado();

    return this.pedidosConEstado().filter(({ pedido }) => {
      if (mesa !== 0 && pedido.mesa?.numero !== mesa) {
        return false;
      }

      if (tipo && normalizarTexto(pedido.origenPedido) !== normalizarTexto(tipo)) {
        return false;
      }

      if (!termino) {
        return true;
      }

      const codigo = normalizarTexto(this.formatearCodigo(pedido.idpedido));
      const cliente = normalizarTexto(pedido.cliente?.nombre);
      const productos = (pedido.detalles ?? [])
        .map((detalle) => normalizarTexto(detalle.producto?.nombre))
        .join(' ');

      return codigo.includes(termino) || cliente.includes(termino) || productos.includes(termino);
    });
  });

  public nuevas = computed(() =>
    this.pedidosFiltrados()
      .filter(({ estado }) => estado === 'PENDIENTE')
      .map(({ pedido }) => pedido),
  );

  public enPreparacion = computed(() =>
    this.pedidosFiltrados()
      .filter(({ estado }) => estado === 'EN_PREPARACION')
      .map(({ pedido }) => pedido),
  );

  public listas = computed(() =>
    this.pedidosFiltrados()
      .filter(({ estado }) => estado === 'LISTO')
      .map(({ pedido }) => pedido),
  );

  public idEstadoEnPreparacion = computed<number | null>(() => {
    const estado = this.estados().find(
      (item) => normalizarEstado(item.nombre) === 'EN_PREPARACION',
    );

    return estado?.idestado ?? null;
  });

  public idEstadoListo = computed<number | null>(() => {
    const estado = this.estados().find((item) => normalizarEstado(item.nombre) === 'LISTO');

    return estado?.idestado ?? null;
  });

  public idEstadoEnCamino = computed<number | null>(() => {
    const estado = this.estados().find((item) => normalizarEstado(item.nombre) === 'EN_CAMINO');

    return estado?.idestado ?? null;
  });

  public mesasDisponibles = computed(() => {
    const mesas = new Map<number, number>();

    for (const pedido of this.pedidos()) {
      if (pedido.mesa?.numero != null) {
        mesas.set(pedido.mesa.numero, pedido.mesa.numero);
      }
    }

    return [...mesas.values()].sort((a, b) => a - b);
  });

  constructor() {
    this.cargarDatos();
    timer(5000,5000).pipe(takeUntilDestroyed()).subscribe(() => { if(!this.cargando() && this.actualizando() === null) this.cargarDatos(true); });
  }

  private cargarDatos(silencioso = false) {
    if (!silencioso) this.cargando.set(true);
    this.error.set(false);
    this.errorOperacion.set(null);

    forkJoin({
      pedidos: this.pedidoservice.listarpedidos(),
      estados: this.pedidoservice.listarestados(),
      pausados: this.pedidoservice.pausados(),
    })
      .pipe(takeUntilDestroyed(this.destroy), finalize(() => this.cargando.set(false)))
      .subscribe({
        next: ({ pedidos, estados, pausados }) => {
          this.pausados.set(pausados);
          this.pedidos.set(pedidos ?? []);
          this.estados.set(estados ?? []);
        },
        error: () => {
          this.pedidos.set([]);
          this.estados.set([]);
          this.error.set(true);
        },
      });
  }

  public actualizarBusqueda(evento: Event) {
    const input = evento.target as HTMLInputElement;
    this.busqueda.set(input.value);
  }

  public seleccionarMesa(evento: Event) {
    const select = evento.target as HTMLSelectElement;
    const valor = Number(select.value);

    this.mesaSeleccionada.set(Number.isFinite(valor) ? valor : 0);
  }

  public seleccionarTipo(evento: Event) {
    const select = evento.target as HTMLSelectElement;

    this.tipoSeleccionado.set(select.value.trim().toUpperCase());
  }

  public aceptarComanda(pedido: Pedido) {
    this.cambiarEstado(
      pedido,
      this.idEstadoEnPreparacion(),
      'PENDIENTE',
      'EN_PREPARACION',
      'No se pudo aceptar la comanda. Inténtalo nuevamente.',
    );
  }

  public marcarListo(pedido: Pedido) {
    this.cambiarEstado(
      pedido,
      this.idEstadoListo(),
      'EN_PREPARACION',
      'LISTO',
      'No se pudo marcar la comanda como lista. Inténtalo nuevamente.',
    );
  }

  public marcarEnvio(pedido: Pedido) {
    this.cambiarEstado(
      pedido,
      this.idEstadoEnCamino(),
      'LISTO',
      'EN_CAMINO',
      'No se pudo registrar el envío de la comanda. Inténtalo nuevamente.',
    );
  }

  private cambiarEstado(
    pedido: Pedido,
    idEstadoDestino: number | null,
    estadoEsperado: string,
    nombreEstadoDestino: string,
    mensajeError: string,
  ) {
    if (this.pausados().includes(pedido.idpedido)) { this.errorOperacion.set('Cancelación solicitada: detén la preparación y consulta con el administrador.'); return; }
    if (idEstadoDestino === null) {
      this.errorOperacion.set(`No está disponible el estado ${nombreEstadoDestino}.`);
      return;
    }

    if (this.actualizando() !== null) {
      return;
    }

    const estadoActual = this.pedidosConEstado().find(
      (item) => item.pedido.idpedido === pedido.idpedido,
    )?.estado;

    if (estadoActual !== estadoEsperado) {
      this.errorOperacion.set('La comanda ya no está en el estado esperado.');
      return;
    }

    this.errorOperacion.set(null);
    this.actualizando.set(pedido.idpedido);

    this.pedidoservice
      .actualizarestado(pedido.idpedido, idEstadoDestino)
      .pipe(finalize(() => this.actualizando.set(null)))
      .subscribe({
        next: (pedidoActualizado) => {
          this.pedidos.update((pedidos) =>
            pedidos.map((item) =>
              item.idpedido === pedido.idpedido
                ? { ...item, estado: pedidoActualizado.estado ?? item.estado }
                : item,
            ),
          );
        },
        error: (error) => {
          this.errorOperacion.set(error.error?.mensaje ?? mensajeError);
        },
      });
  }

  public formatearCodigo(idpedido: number): string {
    return `#P${String(idpedido).padStart(5, '0')}`;
  }

  public calcularTiempo(fecha: string): string {
    const fechaPedido = new Date(fecha);

    if (Number.isNaN(fechaPedido.getTime())) {
      return '';
    }

    const minutos = Math.max(0, Math.floor((Date.now() - fechaPedido.getTime()) / 60000));

    return `${minutos} min`;
  }

  public mesaTexto(pedido: Pedido): string {
    return pedido.mesa?.numero != null ? `Mesa ${pedido.mesa.numero}` : 'Para llevar';
  }
}
