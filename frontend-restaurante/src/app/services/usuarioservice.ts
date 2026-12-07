import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { appsettings } from '../configuracion/appsettings';

export interface RolPersonal {
  idrol: number;
  nombre: string;
}

export interface CuentaPersonal {
  idusuario: number;
  nombre: string;
  login: string;
}

export interface CorreoPersonal {
  correo: string;
  verificado: boolean;
}

interface NuevoUsuario {
  nombre: string;
  login: string;
  clave: string;
  idroles: number[];
}

@Injectable({ providedIn: 'root' })
export class Usuarioservice {
  private readonly http = inject(HttpClient);

  listarRoles() {
    return this.http.get<RolPersonal[]>(appsettings.apiurl + 'roles');
  }

  enviarVerificacionCorreo() {
    return this.http.post<void>(appsettings.apiurl + 'auth/recuperacion/enviar-verificacion', {});
  }

  listarUsuarios() {
    return this.http.get<CuentaPersonal[]>(appsettings.apiurl + 'usuarios');
  }

  consultarCorreo(id: number) {
    return this.http.get<CorreoPersonal>(appsettings.apiurl + 'usuarios/' + id + '/correo');
  }

  guardarCorreo(id: number, correo: string) {
    return this.http.put<CorreoPersonal>(appsettings.apiurl + 'usuarios/' + id + '/correo', { correo });
  }

  verificarCorreoCuenta(id: number) {
    return this.http.post<void>(appsettings.apiurl + 'usuarios/' + id + '/correo/verificacion', {});
  }

  restablecerClave(idusuario: number, clave: string) {
    return this.http.put<CuentaPersonal>(appsettings.apiurl + 'usuarios/' + idusuario + '/clave', { clave });
  }

  registrar(datos: NuevoUsuario) {
    return this.http.post<{ login: string }>(appsettings.apiurl + 'usuarios', datos);
  }
}
