import { HttpInterceptorFn } from '@angular/common/http';
import { appsettings } from '../configuracion/appsettings';

const METODOS_MODIFICAN = ['POST', 'PUT', 'PATCH', 'DELETE'];
const NOMBRE_COOKIE_CSRF = 'XSRF-TOKEN';
const NOMBRE_CABECERA_CSRF = 'X-XSRF-TOKEN';

export const autenticacionInterceptor: HttpInterceptorFn = (solicitud, siguiente) => {
  if (!esSolicitudAlBackend(solicitud.url)) {
    return siguiente(solicitud);
  }

  const cabeceras: Record<string, string> = {};

  if (METODOS_MODIFICAN.includes(solicitud.method)) {
    const token = obtenerTokenCsrf();
    if (token && !solicitud.headers.has(NOMBRE_CABECERA_CSRF)) {
      cabeceras[NOMBRE_CABECERA_CSRF] = token;
    }
  }

  return siguiente(
    solicitud.clone({
      withCredentials: true,
      setHeaders: cabeceras,
    }),
  );
};

function esSolicitudAlBackend(url: string): boolean {
  return url.startsWith(appsettings.apiurl);
}

function obtenerTokenCsrf(): string | null {
  const prefijo = `${NOMBRE_COOKIE_CSRF}=`;

  for (const parte of document.cookie.split(';')) {
    const contenido = parte.trim();
    if (!contenido.startsWith(prefijo)) {
      continue;
    }

    const valor = contenido.slice(prefijo.length);
    if (!valor) {
      return null;
    }

    try {
      return decodeURIComponent(valor);
    } catch {
      return valor;
    }
  }

  return null;
}
