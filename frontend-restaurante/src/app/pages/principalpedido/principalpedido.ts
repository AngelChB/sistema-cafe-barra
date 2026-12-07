import { CommonModule } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { NgbModal } from '@ng-bootstrap/ng-bootstrap';
import { catchError, exhaustMap, finalize, firstValueFrom, forkJoin, merge, of, Subject, timer } from 'rxjs';
import { Categoria } from '../../models/Categoria';
import { EstadoPedido } from '../../models/EstadoPedido';
import { MesaPedido, Pedido } from '../../models/Pedido';
import { Mesaservice } from '../../services/mesaservice';
import { FiltroCategoria } from '../../models/presentacion/FiltroCategoria';
import { PedidoConEstado } from '../../models/presentacion/PedidoConEstado';
import { ProductoSeleccionado } from '../../models/presentacion/ProductoSeleccionado';
import { Producto } from '../../models/Producto';
import { Categoriaservice } from '../../services/categoriaservice';
import { Pedidoservice } from '../../services/pedidoservice';
import { Productoservice } from '../../services/productoservice';
import { Detallepedido } from '../detallepedido/detallepedido';
import { Qrmesasservice } from '../../services/qrmesasservice';
import { ErrorQrMesas } from '../../services/qrmesas-pdf';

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
  selector: 'app-principalpedido',
  imports: [CommonModule, RouterLink],
  templateUrl: './principalpedido.html',
  styleUrl: './principalpedido.css',
})
export class Principalpedido {
  private productoservice = inject(Productoservice);
  private categoriaservice = inject(Categoriaservice);
  private pedidoservice = inject(Pedidoservice);
  private modalService = inject(NgbModal);
  private mesaservice = inject(Mesaservice);
  private readonly qrMesas = inject(Qrmesasservice);
  public readonly descargandoQr = signal(false);
  public readonly avisoQr = signal('');
  public readonly errorQr = signal('');
  private refrescarMesas = new Subject<void>();
  public mesas = signal<MesaPedido[]>([]);
  public cargandoMesas = signal(true);
  public errorMesas = signal(false);
  public libres = computed(() => this.mesas().filter(mesa => mesa.estado === 'LIBRE').length);
  public ocupadas = computed(() => this.mesas().filter(mesa => mesa.estado === 'OCUPADA').length);

  public productos = signal<Producto[]>([]);
  public categorias = signal<Categoria[]>([]);
  public pedidos = signal<Pedido[]>([]);
  public estados = signal<EstadoPedido[]>([]);
  public busqueda = signal('');
  public categoriaSeleccionada = signal(0);
  public cargando = signal(true);
  public error = signal(false);
  private cantidades = signal<Record<number, number>>({});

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

  public filtros = computed<FiltroCategoria[]>(() => [
    { id: 0, nombre: 'Todos', icono: 'bi-grid-fill' },
    ...this.categorias()
      .filter((categoria) => this.productosDisponibles().some(
        (producto) => producto.categoria?.idcategoria === categoria.idcategoria,
      ))
      .map((categoria) => ({
        id: categoria.idcategoria,
        nombre: categoria.nombre,
        icono: this.iconoCategoria(categoria.nombre),
      })),
  ]);

  public productosDisponibles = computed(() =>
    this.productos().filter((producto) => producto.disponible === true),
  );

  public productosFiltrados = computed(() => {
    const termino = normalizarTexto(this.busqueda());
    const categoriaId = this.categoriaSeleccionada();

    return this.productosDisponibles().filter((producto) => {
      const coincideNombre = !termino || normalizarTexto(producto.nombre).includes(termino);
      const coincideCategoria =
        categoriaId === 0 || producto.categoria?.idcategoria === categoriaId;

      return coincideNombre && coincideCategoria;
    });
  });

  public productosSeleccionados = computed<ProductoSeleccionado[]>(() => {
    const cantidades = this.cantidades();

    return this.productos()
      .filter(
        (producto) => producto.disponible === true && (cantidades[producto.idproducto] ?? 0) > 0,
      )
      .map((producto) => {
        const cantidad = cantidades[producto.idproducto] ?? 0;

        return {
          producto,
          cantidad,
          subtotal: cantidad * Number(producto.precio ?? 0),
        };
      });
  });

  public totalArticulos = computed(() =>
    this.productosSeleccionados().reduce((total, item) => total + item.cantidad, 0),
  );

  public totalPrecio = computed(() =>
    this.productosSeleccionados().reduce((total, item) => total + item.subtotal, 0),
  );

  public haySeleccion = computed(() => this.totalArticulos() > 0);

  public pedidosDelDia = computed(
    () => this.pedidos().filter((pedido) => this.esHoy(pedido.fecha)).length,
  );

  public pendientes = computed(() => this.contarEstado('PENDIENTE'));

  public listos = computed(() => this.contarEstado('LISTO'));

  public enPreparacion = computed(() => this.contarEstado('EN_PREPARACION'));

  public idEstadoPendiente = computed<number | null>(() => {
    const estado = this.estados().find((item) => normalizarEstado(item.nombre) === 'PENDIENTE');

    return estado?.idestado ?? null;
  });

  constructor() {
    this.cargarDatos();
    merge(timer(0, 10000), this.refrescarMesas).pipe(
      exhaustMap(() => this.mesaservice.listarmesas().pipe(catchError(() => of(null)))),
      takeUntilDestroyed(),
    ).subscribe((mesas) => {
      this.cargandoMesas.set(false);
      this.errorMesas.set(mesas === null);
      if (mesas !== null) this.mesas.set([...mesas].sort((a, b) => a.numero - b.numero));
    });
  }

  public actualizarMesas() {
    this.refrescarMesas.next();
  }

  public async descargarQrMesas(): Promise<void> {
    if (this.descargandoQr()) return;
    this.avisoQr.set('');
    this.errorQr.set('');
    this.descargandoQr.set(true);
    try {
      const origen = await this.qrMesas.comprobarDireccion();
      const mesas = await firstValueFrom(this.mesaservice.listarmesas());
      await this.qrMesas.descargar(origen, mesas);
      this.avisoQr.set('PDF de QR descargado. Los celulares deben estar en la misma red que esta laptop. Si cambias de red, descarga un PDF nuevo.');
    } catch (error) {
      this.errorQr.set(error instanceof ErrorQrMesas ? error.message : 'No se pudo descargar el PDF. Comprueba la conexión y vuelve a intentarlo.');
    } finally {
      this.descargandoQr.set(false);
    }
  }

  private cargarDatos() {
    this.cargando.set(true);
    this.error.set(false);

    forkJoin({
      productos: this.productoservice.listarproductos(),
      categorias: this.categoriaservice.listarcategorias(),
      pedidos: this.pedidoservice.listarpedidos(),
      estados: this.pedidoservice.listarestados(),
    })
      .pipe(finalize(() => this.cargando.set(false)))
      .subscribe({
        next: ({ productos, categorias, pedidos, estados }) => {
          this.productos.set(productos ?? []);
          this.categorias.set(categorias ?? []);
          this.pedidos.set(pedidos ?? []);
          this.estados.set(estados ?? []);
        },
        error: () => {
          this.productos.set([]);
          this.categorias.set([]);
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

  public seleccionarCategoria(idcategoria: number) {
    this.categoriaSeleccionada.set(idcategoria);
  }

  public cantidadProducto(idproducto: number): number {
    return this.cantidades()[idproducto] ?? 0;
  }

  public aumentarCantidad(producto: Producto) {
    if (producto.disponible !== true) {
      return;
    }

    this.cantidades.update((cantidades) => ({
      ...cantidades,
      [producto.idproducto]: (cantidades[producto.idproducto] ?? 0) + 1,
    }));
  }

  public disminuirCantidad(producto: Producto) {
    const cantidadActual = this.cantidadProducto(producto.idproducto);

    if (cantidadActual <= 0) {
      return;
    }

    this.cantidades.update((cantidades) => {
      const siguientes = { ...cantidades };
      const siguienteCantidad = cantidadActual - 1;

      if (siguienteCantidad <= 0) {
        delete siguientes[producto.idproducto];
      } else {
        siguientes[producto.idproducto] = siguienteCantidad;
      }

      return siguientes;
    });
  }

  public abrirModalRegistro() {
    if (!this.haySeleccion()) {
      return;
    }

    const modalRef = this.modalService.open(Detallepedido, {
      windowClass: 'restaurante-pedido-registro-modal',
      backdropClass: 'restaurante-pedido-registro-backdrop',
      centered: true,
      backdrop: 'static',
    });

    modalRef.componentInstance.items = this.productosSeleccionados();
    modalRef.componentInstance.totalArticulos = this.totalArticulos();
    modalRef.componentInstance.totalPrecio = this.totalPrecio();
    modalRef.componentInstance.idEstadoPendiente = this.idEstadoPendiente();

    modalRef.closed.subscribe({
      next: (pedidoGuardado: Pedido) => {
        this.limpiarSeleccion();
        this.pedidos.update((pedidos) => [pedidoGuardado, ...pedidos]);
        this.actualizarMesas();
      },
    });

    modalRef.dismissed.subscribe({
      next: (motivo) => {
        if (motivo === 'cancelar') {
          this.limpiarSeleccion();
        }
      },
    });
  }

  public formatearPrecio(precio: number): string {
    return `S/ ${Number(precio ?? 0).toFixed(2)}`;
  }

  private limpiarSeleccion() {
    this.cantidades.set({});
  }

  private contarEstado(nombreEstado: string): number {
    return this.pedidosConEstado().filter(({ estado }) => estado === nombreEstado).length;
  }

  private esHoy(fecha: string): boolean {
    const fechaPedido = new Date(fecha);

    if (Number.isNaN(fechaPedido.getTime())) {
      return false;
    }

    const hoy = new Date();

    return (
      fechaPedido.getFullYear() === hoy.getFullYear() &&
      fechaPedido.getMonth() === hoy.getMonth() &&
      fechaPedido.getDate() === hoy.getDate()
    );
  }

  private iconoCategoria(nombre: string): string {
    const texto = normalizarTexto(nombre);

    if (texto.includes('cafe')) {
      return 'bi-cup-hot';
    }

    if (texto.includes('bebida')) {
      return 'bi-cup-straw';
    }

    if (texto.includes('postre')) {
      return 'bi-cake2';
    }

    return 'bi-tag';
  }
}
