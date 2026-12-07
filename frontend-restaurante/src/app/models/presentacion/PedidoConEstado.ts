import { Pedido } from '../Pedido';

export interface PedidoConEstado {
  pedido: Pedido;
  estado: string;
}

export interface PedidoConEstadoConTotal extends PedidoConEstado {
  total: number;
}
