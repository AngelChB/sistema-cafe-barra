import { Categoria } from './Categoria';

export interface Producto {
  idproducto: number;
  nombre: string;
  descripcion: string;
  precio: number;
  disponible: boolean;
  categoria: Categoria;
  urlimg?: string | null;
}

