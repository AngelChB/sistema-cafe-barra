import { rutaFotoProducto } from './productoservice';
import { appsettings } from '../configuracion/appsettings';

describe('Fotos de productos con API del mismo origen', () => {
  it('resuelve imágenes del backend mediante el proxy, sin localhost del cliente', () => {
    expect(rutaFotoProducto('/productos/fotos/ejemplo.png')).toBe(appsettings.apiurl+'productos/fotos/ejemplo.png');
  });
  it('conserva los recursos estáticos y las imágenes ausentes', () => {
    expect(rutaFotoProducto('/assets/productos/cafe.jpg')).toBe('/assets/productos/cafe.jpg');
    expect(rutaFotoProducto(null)).toBeNull();
  });
});
