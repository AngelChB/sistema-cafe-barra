import { Producto } from './Producto';

export interface DetallePedido {
  iddetalle: number;
  producto: Producto;
  cantidad: number;
  precioUnitario: number;
  observacion?: string | null;
  idpedido: number;
}
