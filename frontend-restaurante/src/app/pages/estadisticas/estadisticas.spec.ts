import { TestBed } from '@angular/core/testing';
import { of,throwError } from 'rxjs';
import { Estadisticas } from './estadisticas';
import { Cajaservice } from '../../services/cajaservice';

describe('Gráficos estadísticos',()=>{
  const servicio={estadisticas:vi.fn()};
  const datos={desde:'2026-11-21',hasta:'2026-11-27',incluyePruebas:true,operaciones:1,total:25,ticketPromedio:25,
    dias:[{fecha:'2026-11-21',operaciones:0,total:0},{fecha:'2026-11-22',operaciones:1,total:25}],
    medios:[{nombre:'Efectivo',operaciones:1,monto:10},{nombre:'Izipay',operaciones:1,monto:15}],productos:[{nombre:'Latte',cantidad:2,importe:25}]};
  beforeEach(()=>{vi.clearAllMocks();servicio.estadisticas.mockReturnValue(of(datos));TestBed.configureTestingModule({imports:[Estadisticas],providers:[{provide:Cajaservice,useValue:servicio}]});});
  it('muestra ventas, desglose mixto y productos sin duplicar el importe',()=>{
    const fixture=TestBed.createComponent(Estadisticas),c=fixture.componentInstance;fixture.detectChanges();
    expect(c.porcentaje(10)).toBe(40);expect(c.porcentaje(15)).toBe(60);const barras=fixture.nativeElement.querySelectorAll('.barra-dia');expect(barras).toHaveLength(2);expect(Number(barras[0].getAttribute('height'))).toBe(0);expect(Number(barras[1].getAttribute('height'))).toBeGreaterThan(0);
    expect(fixture.nativeElement.querySelector('svg')).not.toBeNull();expect(fixture.nativeElement.textContent).toContain('Latte');expect(fixture.nativeElement.textContent).toContain('Total cobrado');expect(fixture.nativeElement.textContent).not.toContain('sandbox');
  });
  it('permite excluir pruebas y rechaza intervalos invertidos sin consultar',()=>{
    const fixture=TestBed.createComponent(Estadisticas),c=fixture.componentInstance;servicio.estadisticas.mockClear();
    c.desde='2026-11-27';c.hasta='2026-11-21';c.consultar();expect(servicio.estadisticas).not.toHaveBeenCalled();
    c.desde='2026-11-21';c.hasta='2026-11-27';c.pruebas=false;c.consultar();expect(servicio.estadisticas).toHaveBeenCalledExactlyOnceWith('2026-11-21','2026-11-27',false);
  });
  it('un fallo de consulta no deja gráficos viejos como si fueran actuales',()=>{
    const fixture=TestBed.createComponent(Estadisticas),c=fixture.componentInstance;servicio.estadisticas.mockReturnValue(throwError(()=>({error:{mensaje:'Intervalo demasiado amplio'}})));
    c.consultar();expect(c.datos()).toBeNull();expect(c.error()).toBe('Intervalo demasiado amplio');
  });
});
