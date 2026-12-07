import type { MesaPedido } from '../models/Pedido';

export class ErrorQrMesas extends Error {}

export function esHostLocalQr(hostname: string): boolean {
  const host = hostname.replace(/^\[|\]$/g, '').toLowerCase();
  return host === 'localhost' || host.endsWith('.localhost') || /^127\./.test(host)
    || host === '0.0.0.0' || host === '::1' || host === '::';
}

export function comprobarOrigenQr(origen: string): string {
  let url: URL;
  try { url = new URL(origen); }
  catch { throw new ErrorQrMesas('No se pudo reconocer la dirección del sistema.'); }
  if (!['http:', 'https:'].includes(url.protocol)) {
    throw new ErrorQrMesas('Abre Gestión Restaurante mediante un enlace HTTP o HTTPS para descargar los QR.');
  }
  if (esHostLocalQr(url.hostname)) {
    throw new ErrorQrMesas('Abre Gestión Restaurante con el enlace de red que aparece al iniciar el sistema, en lugar de localhost. Después pulsa otra vez Descargar QR de mesas.');
  }
  return url.origin;
}

export function prepararMesasQr(origen: string, mesas: readonly MesaPedido[]) {
  const direccion = comprobarOrigenQr(origen);
  if (!mesas.length) throw new ErrorQrMesas('No hay mesas registradas para generar los QR.');
  const numeros = new Set<number>();
  return [...mesas].sort((a, b) => a.numero - b.numero).map(mesa => {
    if (!Number.isSafeInteger(mesa.numero) || mesa.numero < 1 || mesa.numero > 2147483647) {
      throw new ErrorQrMesas('Hay una mesa con un número inválido. Actualiza las mesas antes de descargar.');
    }
    if (numeros.has(mesa.numero)) throw new ErrorQrMesas('Hay números de mesa repetidos. Revisa las mesas antes de descargar.');
    numeros.add(mesa.numero);
    return { numero: mesa.numero, enlace: new URL('/carta/' + mesa.numero, direccion).href };
  });
}

export async function crearPdfMesasQr(origen: string, mesas: readonly MesaPedido[], fecha = new Date()) {
  const direccion = comprobarOrigenQr(origen);
  const tarjetas = prepararMesasQr(direccion, mesas);
  const [{ jsPDF }, qr] = await Promise.all([import('jspdf'), import('qrcode')]);
  const pdf = new jsPDF({ unit: 'mm', format: 'a4', compress: true, putOnlyUsedFonts: true });
  pdf.setProperties({ title: 'QR de mesas - Gestión Restaurante', subject: direccion, author: 'Gestión Restaurante' });
  const fechaTexto = new Intl.DateTimeFormat('es-PE', { dateStyle: 'short', timeStyle: 'short', timeZone: 'America/Lima' }).format(fecha);
  const paginas = Math.ceil(tarjetas.length / 4);
  for (let pagina = 0; pagina < paginas; pagina++) {
    if (pagina) pdf.addPage();
    pdf.setTextColor(77, 60, 47);
    pdf.setFont('helvetica', 'bold');
    pdf.setFontSize(16);
    pdf.text('Gestión Restaurante', 14, 18);
    pdf.setFont('helvetica', 'normal');
    pdf.setFontSize(10);
    pdf.text('Carta y pedidos', 14, 25);
    pdf.text('Carta digital por mesa', 196, 18, { align: 'right' });
    pdf.setFontSize(8);
    pdf.text(pdf.splitTextToSize(direccion, 182), 14, 33);
    pdf.setDrawColor(218, 207, 195);
    pdf.setLineWidth(0.3);
    pdf.line(14, 42, 196, 42);
    for (const [posicion, tarjeta] of tarjetas.slice(pagina * 4, pagina * 4 + 4).entries()) {
      const x = 14 + (posicion % 2) * 96;
      const y = 50 + Math.floor(posicion / 2) * 112;
      pdf.setDrawColor(218, 207, 195);
      pdf.roundedRect(x, y, 86, 108, 3, 3);
      pdf.setTextColor(77, 60, 47);
      pdf.setFont('helvetica', 'bold');
      pdf.setFontSize(19);
      pdf.text('Mesa ' + tarjeta.numero, x + 43, y + 14, { align: 'center' });
      const matriz = qr.create(tarjeta.enlace, { errorCorrectionLevel: 'M' }).modules;
      const modulo = 59 / (matriz.size + 8);
      const qrX = x + 13.5 + modulo * 4;
      const qrY = y + 24 + modulo * 4;
      pdf.setFillColor(0, 0, 0);
      for (let fila = 0; fila < matriz.size; fila++) {
        let columna = 0;
        while (columna < matriz.size) {
          if (!matriz.get(fila, columna)) { columna++; continue; }
          const inicio = columna;
          while (columna < matriz.size && matriz.get(fila, columna)) columna++;
          pdf.rect(qrX + inicio * modulo, qrY + fila * modulo, (columna - inicio) * modulo, modulo, 'F');
        }
      }
      pdf.link(x + 13.5, y + 24, 59, 59, { url: tarjeta.enlace });
      pdf.setFont('helvetica', 'normal');
      pdf.setFontSize(10);
      pdf.text('Escanea para ver la carta', x + 43, y + 91, { align: 'center' });
      pdf.setFontSize(8);
      pdf.text('o pulsa aquí para abrirla', x + 43, y + 99, { align: 'center' });
      pdf.link(x + 10, y + 94, 66, 8, { url: tarjeta.enlace });
    }
    pdf.setFont('helvetica', 'normal');
    pdf.setFontSize(7);
    pdf.setTextColor(100, 88, 78);
    pdf.text('Conéctate a la misma red que el restaurante.', 14, 282);
    pdf.text('Generado: ' + fechaTexto, 14, 287);
    pdf.text((pagina + 1) + ' / ' + paginas, 196, 287, { align: 'right' });
  }
  return pdf;
}
