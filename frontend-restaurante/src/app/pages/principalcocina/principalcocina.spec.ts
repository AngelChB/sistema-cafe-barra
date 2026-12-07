import { TestBed } from '@angular/core/testing';
import { of, Subject } from 'rxjs';
import { Pedidoservice } from '../../services/pedidoservice';
import { Principalcocina } from './principalcocina';

describe('Salida de Cocina hacia la mesa', () => {
  it('Marcar envío usa EN_CAMINO, retira la comanda y evita envíos repetidos', () => {
    const listo = { idestado: 3, nombre: 'LISTO' };
    const enCamino = { idestado: 8, nombre: 'EN_CAMINO' };
    const pedido = { idpedido: 40, fecha: '2026-11-21T10:00:00', estado: listo, detalles: [] };
    const respuesta = new Subject<any>();
    const servicio = { pausados: vi.fn(() => of([])), listarpedidos: vi.fn(() => of([pedido])),
      listarestados: vi.fn(() => of([listo, enCamino, { idestado: 4, nombre: 'ENTREGADO' }])),
      actualizarestado: vi.fn(() => respuesta) };
    TestBed.configureTestingModule({ imports: [Principalcocina], providers: [{provide: Pedidoservice, useValue: servicio}] });
    const f = TestBed.createComponent(Principalcocina); f.detectChanges();
    expect(f.componentInstance.listas()).toHaveLength(1);
    f.componentInstance.marcarEnvio(pedido); f.componentInstance.marcarEnvio(pedido);
    expect(servicio.actualizarestado).toHaveBeenCalledExactlyOnceWith(40, 8);
    respuesta.next({...pedido, estado: enCamino}); respuesta.complete(); f.detectChanges();
    expect(f.componentInstance.listas()).toHaveLength(0);
    expect(f.componentInstance.pedidos()[0].estado?.nombre).toBe('EN_CAMINO');
  });
});
