import { TestBed } from '@angular/core/testing';
import { of, Subject } from 'rxjs';
import { CuentaPersonal, Usuarioservice } from '../../services/usuarioservice';
import { Restablecerclave } from './restablecerclave';

describe('Restablecerclave', () => {
  it('filtra por usuario y envía la clave confirmada solo a la cuenta elegida', async () => {
    const cuenta = { idusuario: 7, login: 'mesero.prueba', nombre: 'Mesero Prueba' };
    const respuesta = new Subject<CuentaPersonal>();
    const restablecerClave = vi.fn().mockReturnValue(respuesta);
    TestBed.configureTestingModule({
      imports: [Restablecerclave],
      providers: [{
        provide: Usuarioservice,
        useValue: {
          listarUsuarios: () => of([cuenta, { idusuario: 1, login: 'admin', nombre: 'Administrador' }]),
          restablecerClave,
        },
      }],
    });

    const fixture = TestBed.createComponent(Restablecerclave);
    const raiz = fixture.nativeElement as HTMLElement;
    const escribir = (selector: string, valor: string) => {
      const entrada = raiz.querySelector<HTMLInputElement>(selector)!;
      entrada.value = valor;
      entrada.dispatchEvent(new Event('input', { bubbles: true }));
    };

    await fixture.whenStable();
    escribir('#buscar-personal', 'MESERO');
    await fixture.whenStable();
    expect(raiz.querySelectorAll('.cuentas li')).toHaveLength(1);
    raiz.querySelector<HTMLButtonElement>('.cuentas button')!.click();
    await fixture.whenStable();

    escribir('#personal-nueva-clave', 'NuevaClave-123');
    escribir('#personal-repetir-clave', 'OtraClave-123');
    raiz.querySelector<HTMLButtonElement>('button[type="submit"]')!.click();
    await fixture.whenStable();
    expect(restablecerClave).not.toHaveBeenCalled();
    expect(raiz.textContent).toContain('Las contraseñas deben coincidir.');

    escribir('#personal-repetir-clave', 'NuevaClave-123');
    raiz.querySelector<HTMLButtonElement>('button[type="submit"]')!.click();
    await fixture.whenStable();
    expect(restablecerClave).toHaveBeenCalledExactlyOnceWith(7, 'NuevaClave-123');
    expect(raiz.textContent).not.toContain('Contraseña restablecida para');

    respuesta.next(cuenta);
    respuesta.complete();
    await fixture.whenStable();
    expect(raiz.textContent).toContain('Contraseña restablecida para mesero.prueba.');
    expect(raiz.querySelector('input[type="password"]')).toBeNull();
  });
});
