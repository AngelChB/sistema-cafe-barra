import { Routes } from '@angular/router';
import { autenticacionGuard } from './guards/autenticacion.guard';
import { invitadoGuard } from './guards/invitado.guard';
import { Iniciarsesion } from './pages/iniciarsesion/iniciarsesion';

export const routes: Routes = [
  {
    path: 'carta/:mesa/pedido/:pedido/pagar',
    loadComponent: () => import('./pages/pagoizipay/pagopublico').then(p => p.Pagopublico),
  },
  {
    path: 'carta/:mesa/mis-pedidos',
    loadComponent: () => import('./pages/mispedidosqr/mispedidosqr').then(pagina => pagina.Mispedidosqr),
  },
  {
    path: 'carta/:mesa/pedido/:pedido',
    loadComponent: () => import('./pages/seguimientoqr/seguimientoqr').then(pagina => pagina.Seguimientoqr),
  },
  {
    path: 'carta/:mesa',
    loadComponent: () => import('./pages/cartamovil/cartamovil').then((pagina) => pagina.Cartamovil),
  },
  {
    path: '',
    loadComponent: () => import('./pages/accesoprincipal').then((pagina) => pagina.AccesoPrincipal),
    data: { opcion: true },
    canActivate: [autenticacionGuard],
  },
  { path: 'login', component: Iniciarsesion, canActivate: [invitadoGuard] },
  { path: 'recuperar', loadComponent: () => import('./pages/recuperar/recuperar').then((pagina) => pagina.Recuperar) },
  {
    path: 'personal',
    loadComponent: () => import('./pages/registropersonal/registropersonal').then((pagina) => pagina.Registropersonal),
    data: { opcion: true, rol: 'ADMINISTRADOR' },
    canActivate: [autenticacionGuard],
  },
  {
    path: 'cocina',
    loadComponent: () =>
      import('./pages/principalcocina/principalcocina').then((pagina) => pagina.Principalcocina),
    data: { opcion: true },
    canActivate: [autenticacionGuard],
  },
  {
    path: 'pedidos',
    loadComponent: () =>
      import('./pages/principalpedido/principalpedido').then((pagina) => pagina.Principalpedido),
    data: { opcion: true },
    canActivate: [autenticacionGuard],
  },
  {
    path: 'cobranza',
    loadComponent: () =>
      import('./pages/principalcobranza/principalcobranza').then((pagina) => pagina.Principalcobranza),
    data: { opcion: true },
    canActivate: [autenticacionGuard],
  },
  {
    path: 'seguimiento',
    loadComponent: () =>
      import('./pages/seguimientopedido/seguimientopedido').then((pagina) => pagina.Seguimientopedido),
    data: { opcion: true },
    canActivate: [autenticacionGuard],
  },
];
