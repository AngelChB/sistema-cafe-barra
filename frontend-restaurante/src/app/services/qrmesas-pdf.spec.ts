import { comprobarOrigenQr, crearPdfMesasQr, prepararMesasQr } from './qrmesas-pdf';

describe('PDF de QR de mesas', () => {
  it('usa la dirección actual y el número de mesa, sin confundirlo con su identificador', () => {
    const mesas = [{ idmesa: 90, numero: 8 }, { idmesa: 35, numero: 2 }];
    expect(prepararMesasQr('http://10.214.44.129:4200/pedidos?x=1', mesas)).toEqual([
      { numero: 2, enlace: 'http://10.214.44.129:4200/carta/2' },
      { numero: 8, enlace: 'http://10.214.44.129:4200/carta/8' },
    ]);
    expect(prepararMesasQr('https://restaurante.example.com', mesas)[0].enlace).toBe('https://restaurante.example.com/carta/2');
    expect(mesas[0].numero).toBe(8);
  });

  it('impide descargar QR con direcciones que solo funcionan en la propia laptop', () => {
    for (const origen of ['http://localhost:4200', 'http://127.0.0.1:4200', 'http://127.1:4200',
      'http://0.0.0.0:4200', 'http://[::1]:4200', 'http://prueba.localhost:4200']) {
      expect(() => comprobarOrigenQr(origen)).toThrow('enlace de red');
    }
    expect(() => comprobarOrigenQr('file:///pedidos')).toThrow('HTTP o HTTPS');
    expect(() => comprobarOrigenQr('sin-direccion')).toThrow('reconocer');
  });

  it('rechaza mesas vacías, inválidas o duplicadas', () => {
    const origen = 'http://192.168.1.25:4200';
    expect(() => prepararMesasQr(origen, [])).toThrow('No hay mesas');
    expect(() => prepararMesasQr(origen, [{ idmesa: 1, numero: 0 }])).toThrow('inválido');
    expect(() => prepararMesasQr(origen, [{ idmesa: 1, numero: 2 }, { idmesa: 2, numero: 2 }])).toThrow('repetidos');
  });

  it('genera todas las mesas en páginas A4 y conserva sus enlaces dentro del PDF', async () => {
    const mesas = Array.from({ length: 10 }, (_, i) => ({ idmesa: i + 20, numero: i + 1 }));
    const pdf = await crearPdfMesasQr('http://10.214.44.129:4200', mesas, new Date('2026-12-04T12:00:00Z'));
    expect(pdf.getNumberOfPages()).toBe(3);
    expect(pdf.internal.pageSize.getWidth()).toBeCloseTo(210, 1);
    expect(pdf.internal.pageSize.getHeight()).toBeCloseTo(297, 1);
    const contenido = pdf.output();
    for (const mesa of mesas) expect(contenido).toContain('/URI (http://10.214.44.129:4200/carta/' + mesa.numero + ')');
    expect(contenido).not.toContain('/carta/20');
  });
});
