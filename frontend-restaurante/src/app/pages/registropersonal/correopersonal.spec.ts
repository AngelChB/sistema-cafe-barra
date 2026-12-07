import { TestBed } from '@angular/core/testing';
import { of, Subject } from 'rxjs';
import { Correopersonal } from './correopersonal';
import { CorreoPersonal, Usuarioservice } from '../../services/usuarioservice';

describe('Correo de recuperación de personal', () => {
  it('guarda la dirección en la cuenta elegida y exige guardarla antes de verificar', async () => {
    const guardado = new Subject<CorreoPersonal>();
    const guardarCorreo = vi.fn().mockReturnValue(guardado);
    const verificarCorreoCuenta = vi.fn().mockReturnValue(of(undefined));
    TestBed.configureTestingModule({
      imports: [Correopersonal],
      providers: [{ provide: Usuarioservice, useValue: {
        listarUsuarios: () => of([{ idusuario: 7, nombre: 'Mesero', login: 'mesero' }]),
        consultarCorreo: () => of({ correo: '', verificado: false }),
        guardarCorreo, verificarCorreoCuenta,
      } }],
    });
    const fixture = TestBed.createComponent(Correopersonal);
    const raiz = fixture.nativeElement as HTMLElement;
    await fixture.whenStable();
    const selector = raiz.querySelector<HTMLSelectElement>('select')!;
    selector.selectedIndex = 1;
    selector.dispatchEvent(new Event('change'));
    await fixture.whenStable();
    const email = raiz.querySelector<HTMLInputElement>('input[type="email"]')!;
    email.value = 'mesero@example.com';
    email.dispatchEvent(new Event('input'));
    await fixture.whenStable();
    expect(raiz.querySelector<HTMLButtonElement>('form button[type="button"]')!.disabled).toBe(true);
    raiz.querySelector('form')!.dispatchEvent(new Event('submit', { cancelable: true }));
    await fixture.whenStable();
    expect(guardarCorreo).toHaveBeenCalledExactlyOnceWith(7, 'mesero@example.com');
    expect(selector.disabled).toBe(true);
    guardado.next({ correo: 'mesero@example.com', verificado: false });
    guardado.complete();
    await fixture.whenStable();
    const verificar = raiz.querySelector<HTMLButtonElement>('form button[type="button"]')!;
    expect(verificar.disabled).toBe(false);
    verificar.click();
    await fixture.whenStable();
    expect(verificarCorreoCuenta).toHaveBeenCalledExactlyOnceWith(7);
    expect(raiz.textContent).toContain('Solicitud recibida');
    email.value = 'otro@example.com';
    email.dispatchEvent(new Event('input'));
    await fixture.whenStable();
    expect(verificar.disabled).toBe(true);
  });
});
