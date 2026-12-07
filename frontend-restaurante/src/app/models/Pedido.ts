import { DetallePedido } from './DetallePedido';
import { EstadoPedido } from './EstadoPedido';

export interface ClientePedido {
  idcliente: number;
  nombre?: string | null;
  telefono?: string | null;
  dni?: string | null;
}

export interface NuevoCliente {
  nombre: string;
  dni?: string | null;
  telefono?: string | null;
}

export interface MesaPedido {
  idmesa: number;
  numero: number;
  estado?: string | null;
}

interface PersonalPedido {
  idusuario: number;
  nombre: string;
}

export interface MovimientoPedido {
  idpedidoestado: number;
  fecha: string;
  estado: EstadoPedido;
  usuario?: PersonalPedido | null;
}

export interface Pedido {
  mesero?: { usuario?: PersonalPedido | null } | null;
  cocinero?: { usuario?: PersonalPedido | null } | null;
  idpedido: number;
  cliente?: ClientePedido | null;
  mesa?: MesaPedido | null;
  fecha: string;
  estado?: EstadoPedido | null;
  origenPedido?: 'QR' | 'MESERO' | null;
  detalles: DetallePedido[];
}

export interface NuevoDetallePedido {
  producto: { idproducto: number };
  cantidad: number;
  observacion?: string | null;
}

export interface NuevoPedido {
  cliente?: { idcliente: number } | null;
  mesa?: { idmesa: number } | null;
  estado: { idestado: number };
  origenPedido: 'QR' | 'MESERO';
  detalles: NuevoDetallePedido[];
}
