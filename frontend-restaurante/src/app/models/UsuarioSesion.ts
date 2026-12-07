export interface OpcionSesion {
  idopcion: number;
  nombre: string;
  endpoint: string;
  orden: number | null;
}

export interface UsuarioSesion {
  idusuario: number;
  nombre: string;
  login: string;
  roles: string[];
  opciones: OpcionSesion[];
}
