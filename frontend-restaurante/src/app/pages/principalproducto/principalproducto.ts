import { Autenticacionservice } from '../../services/autenticacionservice';
import { CommonModule } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { NgbModal } from '@ng-bootstrap/ng-bootstrap';
import { finalize } from 'rxjs';
import { CATEGORIA_FUERA_DE_CARTA, Categoria } from '../../models/Categoria';
import { FiltroCategoria } from '../../models/presentacion/FiltroCategoria';
import { Producto } from '../../models/Producto';
import { Categoriaservice } from '../../services/categoriaservice';
import { Productoservice } from '../../services/productoservice';
import { Detalleproducto } from '../detalleproducto/detalleproducto';

type CategoriaResumen = Pick<Categoria, 'idcategoria' | 'nombre'> & {
  cantidad: number;
  icono: string;
};

@Component({
  selector: 'app-principalproducto',
  imports: [CommonModule],
  templateUrl: './principalproducto.html',
  styleUrl: './principalproducto.css',
})
export class Principalproducto {
  private productoservice = inject(Productoservice);
  private categoriaservice = inject(Categoriaservice);
  protected readonly esAdministrador = inject(Autenticacionservice).esAdministrador;
  private modalService = inject(NgbModal);

  public productos = signal<Producto[]>([]);
  public categorias = signal<Categoria[]>([]);
  public error = signal(false);
  public errorDisponibilidad = signal<string | null>(null);
  public busqueda = signal('');
  public categoriaSeleccionada = signal(0);
  public actualizandoDisponibilidad = signal<Set<number>>(new Set<number>());

  public totalProductos = computed(() => this.productos().length);

  public productosDisponibles = computed(
    () => this.productos().filter((producto) => producto.disponible === true).length,
  );

  public productosNoDisponibles = computed(
    () => this.productos().filter((producto) => producto.disponible !== true).length,
  );

  public resumenCategorias = computed<CategoriaResumen[]>(() => {
    const categorias = this.categoriasParaResumen();
    const productos = this.productos();

    return categorias.map((categoria) => ({
      idcategoria: categoria.idcategoria,
      nombre: categoria.nombre,
      cantidad: productos.filter(
        (producto) => producto.categoria?.idcategoria === categoria.idcategoria,
      ).length,
      icono: this.iconoCategoria(categoria.nombre),
    }));
  });

  public totalCategorias = computed(() => this.resumenCategorias().length);

  public filtros = computed<FiltroCategoria[]>(() => [
    { id: 0, nombre: 'Todos', icono: 'bi-grid-fill' },
    ...this.resumenCategorias().map((categoria) => ({
      id: categoria.idcategoria,
      nombre: categoria.nombre,
      icono: categoria.icono,
    })),
  ]);

  public productosFiltrados = computed(() => {
    const termino = this.normalizarTexto(this.busqueda().trim());
    const categoriaId = this.categoriaSeleccionada();

    return this.productos().filter((producto) => {
      const coincideNombre = !termino || this.normalizarTexto(producto.nombre).includes(termino);
      const coincideCategoria =
        categoriaId === 0 || producto.categoria?.idcategoria === categoriaId;

      return coincideNombre && coincideCategoria;
    });
  });

  constructor() {
    this.cargarDatos();
  }

  private cargarDatos() {
    this.error.set(false);

    this.productoservice.listarproductos().subscribe({
      next: (data) => this.productos.set(
        data.filter((producto) => producto.categoria?.nombre !== CATEGORIA_FUERA_DE_CARTA),
      ),
      error: () => this.error.set(true),
    });

    this.categoriaservice.listarcategorias().subscribe({
      next: (data) => this.categorias.set(
        data.filter((categoria) => categoria.nombre !== CATEGORIA_FUERA_DE_CARTA),
      ),
      error: () => this.error.set(true),
    });
  }

  public abrirModalNuevoProducto() {
    this.abrirModalProducto();
  }

  public abrirModalEditarProducto(producto: Producto) {
    this.abrirModalProducto(producto);
  }

  private abrirModalProducto(producto?: Producto) {
    const modalRef = this.modalService.open(Detalleproducto, {
      windowClass: 'restaurante-producto-modal',
      backdropClass: 'restaurante-producto-backdrop',
      centered: true,
    });

    modalRef.componentInstance.categorias = this.categoriasParaResumen();

    if (producto) {
      modalRef.componentInstance.producto = producto;
    }

    modalRef.closed.subscribe({
      next: (productoGuardado: Producto) => {
        this.actualizarProductoEnLista(productoGuardado);
      },
    });
  }

  private actualizarProductoEnLista(productoGuardado: Producto): void {
    this.productos.update((productos) => {
      const existe = productos.some(
        (producto) => producto.idproducto === productoGuardado.idproducto,
      );

      if (existe) {
        return productos.map((producto) =>
          producto.idproducto === productoGuardado.idproducto ? productoGuardado : producto,
        );
      }

      return [...productos, productoGuardado];
    });
  }

  public actualizarBusqueda(evento: Event) {
    const input = evento.target as HTMLInputElement;
    this.busqueda.set(input.value);
  }

  public seleccionarCategoria(idcategoria: number) {
    this.categoriaSeleccionada.set(idcategoria);
  }

  public estaActualizando(idproducto: number): boolean {
    return this.actualizandoDisponibilidad().has(idproducto);
  }

  public cambiarDisponibilidad(producto: Producto): void {
    if (this.estaActualizando(producto.idproducto)) {
      return;
    }

    const disponibleAnterior = producto.disponible === true;
    const disponibleNuevo = !disponibleAnterior;
    const productoActualizado: Producto = {
      ...producto,
      disponible: disponibleNuevo,
    };

    this.errorDisponibilidad.set(null);
    this.establecerActualizando(producto.idproducto, true);
    this.actualizarDisponibilidadEnLista(producto.idproducto, disponibleNuevo);

    this.productoservice
      .actualizarproducto(productoActualizado)
      .pipe(finalize(() => this.establecerActualizando(producto.idproducto, false)))
      .subscribe({
        next: (guardado) => {
          this.actualizarDisponibilidadEnLista(producto.idproducto, guardado.disponible === true);
        },
        error: () => {
          this.actualizarDisponibilidadEnLista(producto.idproducto, disponibleAnterior);
          this.errorDisponibilidad.set(
            'No se pudo actualizar la disponibilidad. Inténtalo nuevamente.',
          );
        },
      });
  }

  public formatearPrecio(precio: number): string {
    return `S/${Number(precio ?? 0).toFixed(2)}`;
  }

  private categoriasParaResumen(): Categoria[] {
    if (this.categorias().length > 0) {
      const ids = new Set(this.productos().map((producto) => producto.categoria?.idcategoria));
      return this.categorias().filter((categoria) => ids.has(categoria.idcategoria));
    }

    const categorias = new Map<number, Categoria>();

    this.productos().forEach((producto) => {
      if (producto.categoria) {
        categorias.set(producto.categoria.idcategoria, producto.categoria);
      }
    });

    return Array.from(categorias.values());
  }

  private actualizarDisponibilidadEnLista(idproducto: number, disponible: boolean): void {
    this.productos.update((productos) =>
      productos.map((producto) =>
        producto.idproducto === idproducto ? { ...producto, disponible } : producto,
      ),
    );
  }

  private establecerActualizando(idproducto: number, actualizando: boolean): void {
    this.actualizandoDisponibilidad.update((actuales) => {
      const siguientes = new Set(actuales);

      if (actualizando) {
        siguientes.add(idproducto);
      } else {
        siguientes.delete(idproducto);
      }

      return siguientes;
    });
  }

  private normalizarTexto(valor: string): string {
    return (valor || '')
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '')
      .toLowerCase();
  }

  private iconoCategoria(nombre: string): string {
    const texto = this.normalizarTexto(nombre);

    if (texto.includes('cafe')) {
      return 'bi-cup-hot';
    }

    if (texto.includes('bebida')) {
      return 'bi-cup-straw';
    }

    if (texto.includes('postre')) {
      return 'bi-cake2';
    }

    if (texto.includes('otro')) {
      return 'bi-three-dots';
    }

    return 'bi-tag';
  }
}

