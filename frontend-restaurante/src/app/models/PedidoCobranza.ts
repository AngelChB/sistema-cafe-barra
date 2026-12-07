export interface PedidoCobranza {
  cuenta?: number | null;
  pedidos?: number[];
  idpedido: number;
  fecha: string;
  cliente: string | null;
  mesa: number | null;
  origenPedido: string | null;
  total: number;
}

export interface DetalleCobranza {
  pedido: PedidoCobranza;
  lineas: LineaCobranza[];
}

interface LineaCobranza {
  iddetalle: number;
  producto: string | null;
  urlimg?: string | null;
  cantidad: number;
  precioUnitario: number;
  subtotal: number;
  observacion: string | null;
}

export type MetodoCobranza = 'EFECTIVO' | 'TARJETA' | 'YAPE_PLIN' | 'IZIPAY' | 'MIXTO';

export interface RegistroPagoCobranza {
  metodo: MetodoCobranza;
  totalEsperado: number;
  montoRecibido?: number;
}

export interface PagoCobranzaConfirmado {
  idpago: number;
  idpedido: number;
  metodo: MetodoCobranza;
  monto: number;
  vuelto: number;
  efectivo?: number;
  izipay?: number;
}

export interface ComprobanteInterno {
  idpago: number;
  fechaPago: string;
  metodoPago: string;
  totalPagado: number;
  detalle: DetalleCobranza;
  efectivo?: number;
  izipay?: number;
  vuelto?: number;
}

export interface PagoResumenCobranza {
  cuenta?: number | null;
  idpago: number;
  idpedido: number;
  fechaPago: string;
  cliente: string | null;
  mesa: number | null;
  metodoPago: string;
  totalPagado: number;
}
