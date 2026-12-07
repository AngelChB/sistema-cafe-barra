import { HttpErrorResponse } from '@angular/common/http';
import { CommonModule } from '@angular/common';
import { AfterViewInit, Component, Input, OnDestroy, inject, signal } from '@angular/core';
import { NgbActiveModal } from '@ng-bootstrap/ng-bootstrap';
import $ from 'jquery';
import { Categoria } from '../../models/Categoria';
import { Producto } from '../../models/Producto';
import { Productoservice } from '../../services/productoservice';

@Component({
  selector: 'app-detalleproducto',
  imports: [CommonModule],
  templateUrl: './detalleproducto.html',
  styleUrl: './detalleproducto.css',
})
export class Detalleproducto implements AfterViewInit, OnDestroy {
  @Input() categorias: Categoria[] = [];

  private productoActual: Producto | null = null;
  private vistaInicializada = false;

  @Input()
  public set producto(producto: Producto | null) {
    this.productoActual = producto;

    if (this.vistaInicializada) {
      this.precargarProducto();
      this.actualizarVistaPrevia();
      this.actualizarTextoDisponibilidad();
    }
  }

  public get producto(): Producto | null {
    return this.productoActual;
  }

  public guardando = signal(false);
  public vistaFoto = signal<string | null>(null);
  public errorFoto = signal<string | null>(null);
  private foto?: File;
  public error = signal<string | null>(null);

  private productoservice = inject(Productoservice);
  private modal = inject(NgbActiveModal);

  public ngAfterViewInit(): void {
    this.vistaInicializada = true;
    this.precargarProducto();

    $('#tnombreproducto, #tprecioproducto, #tcategoriaproducto').on('input change', () =>
      this.actualizarVistaPrevia(),
    );

    $('#tdisponibleproducto').on('change', () => this.actualizarTextoDisponibilidad());

    this.actualizarVistaPrevia();
    this.actualizarTextoDisponibilidad();
  }

  public ngOnDestroy(): void {
    const vista = this.vistaFoto();
    if (vista) URL.revokeObjectURL(vista);
    $('#tnombreproducto, #tprecioproducto, #tcategoriaproducto').off('input change');
    $('#tdisponibleproducto').off('change');
  }

  public seleccionarFoto(evento: Event): void {
    const selector = evento.target as HTMLInputElement;
    const foto = selector.files?.[0];
    selector.value = '';
    if (!foto) return;

    if (!['image/jpeg', 'image/png'].includes(foto.type) || !foto.size || foto.size > 5 * 1024 * 1024) {
      this.errorFoto.set('Selecciona una foto JPG o PNG de hasta 5 MB.');
      return;
    }

    const anterior = this.vistaFoto();
    if (anterior) URL.revokeObjectURL(anterior);
    this.errorFoto.set(null);
    this.foto = foto;
    this.vistaFoto.set(URL.createObjectURL(foto));
  }

  public guardar(): void {
    if (this.guardando() || this.errorFoto()) {
      return;
    }

    const nombre = String($('#tnombreproducto').val() ?? '').trim();
    const descripcion = String($('#tdescripcionproducto').val() ?? '').trim();
    const precio = Number($('#tprecioproducto').val());
    const idcategoria = Number($('#tcategoriaproducto').val());
    const disponible = $('#tdisponibleproducto').is(':checked');

    if (!nombre) {
      this.error.set('Ingresa el nombre del producto.');
      return;
    }

    if (!Number.isFinite(precio) || precio <= 0) {
      this.error.set('Ingresa un precio válido mayor que cero.');
      return;
    }

    const categoria = this.categorias.find((item) => item.idcategoria === idcategoria);

    if (!categoria) {
      this.error.set('Selecciona una categoría.');
      return;
    }

    this.error.set(null);
    this.guardando.set(true);

    const datos: Omit<Producto, 'idproducto'> = {
      nombre,
      descripcion,
      precio,
      disponible,
      categoria: {
        idcategoria: categoria.idcategoria,
        nombre: categoria.nombre,
      },
    };

    const productoEditado = this.producto;
    const peticion = productoEditado
      ? this.productoservice.actualizarproducto({
          ...productoEditado,
          ...datos,
        }, this.foto)
      : this.productoservice.crearproducto(datos, this.foto);

    peticion.subscribe({
      next: (productoGuardado) => this.modal.close(productoGuardado),
      error: (respuesta: HttpErrorResponse) => {
        const mensaje = respuesta.status === 413 ? 'La foto supera el límite de 5 MB.' : respuesta.error?.mensaje;
        this.error.set(mensaje || (
          productoEditado
            ? 'No se pudo actualizar el producto. Inténtalo nuevamente.'
            : 'No se pudo registrar el producto. Inténtalo nuevamente.'),
        );
        this.guardando.set(false);
      },
    });
  }

  public cancelar(): void {
    if (!this.guardando()) this.modal.dismiss('cancel');
  }

  private precargarProducto(): void {
    const producto = this.producto;

    if (!producto) {
      return;
    }

    $('#tnombreproducto').val(producto.nombre ?? '');
    $('#tdescripcionproducto').val(producto.descripcion ?? '');
    $('#tprecioproducto').val(String(producto.precio ?? ''));
    $('#tcategoriaproducto').val(producto.categoria ? String(producto.categoria.idcategoria) : '');
    $('#tdisponibleproducto').prop('checked', producto.disponible === true);
  }

  private actualizarVistaPrevia(): void {
    const nombre = String($('#tnombreproducto').val() ?? '').trim();
    const precio = Number($('#tprecioproducto').val());
    const idcategoria = Number($('#tcategoriaproducto').val());
    const categoria = this.categorias.find((item) => item.idcategoria === idcategoria);

    $('#vista-nombre').text(nombre || 'Nombre del producto');
    $('#vista-precio').text(
      Number.isFinite(precio) && precio > 0 ? `S/${precio.toFixed(2)}` : 'S/0.00',
    );
    $('#vista-categoria').text(categoria?.nombre || 'Categoría');
  }

  private actualizarTextoDisponibilidad(): void {
    $('#texto-disponibilidad').text(
      $('#tdisponibleproducto').is(':checked') ? 'Disponible' : 'No disponible',
    );
  }
}
