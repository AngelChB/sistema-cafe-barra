import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { App } from './app';
import { appsettings } from './configuracion/appsettings';
import { Autenticacionservice } from './services/autenticacionservice';
import { autenticacionInterceptor } from './interceptors/autenticacion.interceptor';

describe('App', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [
        provideRouter([
          { path: '', data: { opcion: true }, children: [] },
          { path: 'cocina', data: { opcion: true }, children: [] },
          { path: 'login', children: [] },
        ]),
        provideHttpClient(withInterceptors([autenticacionInterceptor])),
        provideHttpClientTesting(),
      ],
    })
      .compileComponents();
  });

  it('should create the app', () => {
    const fixture = TestBed.createComponent(App);
    const app = fixture.componentInstance;
    expect(app).toBeTruthy();
  });

  it('renderiza la marca antes de cargar una opción', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('.topbar-titulo')?.textContent?.trim()).toBe('Gestión Restaurante');
  });

  it('renderiza las opciones autorizadas en el orden de sesión y conserva Salir', async () => {
    const auth = TestBed.inject(Autenticacionservice);
    const http = TestBed.inject(HttpTestingController);
    auth.consultarSesion().subscribe();
    http.expectOne(appsettings.apiurl + 'auth/sesion').flush({
      idusuario: 1,
      nombre: 'Prueba',
      login: 'prueba',
      roles: ['ADMINISTRADOR', 'COCINERO'],
      opciones: [
        { idopcion: 5, nombre: 'Cocina', endpoint: '/cocina', orden: 1 },
        { idopcion: 6, nombre: 'Login', endpoint: '/login', orden: 2 },
        { idopcion: 7, nombre: 'Productos', endpoint: '/', orden: 3 },
      ],
    });

    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const menu = fixture.nativeElement.querySelector('.sidebar-nav') as HTMLElement;
    expect([...menu.querySelectorAll('a')].map((enlace) => enlace.textContent?.trim()))
      .toEqual(['Cocina', 'Productos']);
    expect(menu.querySelector('.nav-salir')?.textContent).toContain('Salir');
    http.verify();
  });
});
