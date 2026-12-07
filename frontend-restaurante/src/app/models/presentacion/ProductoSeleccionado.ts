import { Producto } from '../Producto';

export interface ProductoSeleccionado {
  producto: Producto;
  cantidad: number;
  subtotal: number;
}
