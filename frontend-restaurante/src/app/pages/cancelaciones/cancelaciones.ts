import { CommonModule } from '@angular/common';
import { Component, DestroyRef, inject, signal, output, OnInit } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { finalize, timer } from 'rxjs';
import { Autenticacionservice } from '../../services/autenticacionservice';
import { Cancelacion, Cancelacionesservice } from '../../services/cancelacionesservice';

@Component({selector:'app-cancelaciones',imports:[CommonModule],templateUrl:'./cancelaciones.html',styleUrl:'./cancelaciones.css'})
export class Cancelaciones implements OnInit {
  ngOnInit(){this.cargar();}
  private servicio=inject(Cancelacionesservice);
  private destroy=inject(DestroyRef);
  readonly admin=inject(Autenticacionservice).esAdministrador;
  readonly cambio=output<void>();
  registros=signal<Cancelacion[]>([]);error=signal('');cargando=signal(false);ocupado=signal(false);
  seleccionado=signal<Cancelacion|null>(null);accion=signal<'aprobar'|'rechazar'>('aprobar');
  nota=signal('');cantidades=signal<Record<number,string>>({});
  foto=signal('');filtro=signal('pendientes');
  constructor(){timer(10000,10000).pipe(takeUntilDestroyed()).subscribe(()=>{if(!this.seleccionado()&&!this.ocupado())this.cargar(true);});this.destroy.onDestroy(()=>this.cerrarFoto());}
  cargar(silencioso=false){if(this.cargando())return;this.cargando.set(true);if(!silencioso)this.error.set('');
    this.servicio.listar().pipe(takeUntilDestroyed(this.destroy),finalize(()=>this.cargando.set(false))).subscribe({next:r=>this.registros.set(r),error:()=>this.error.set('No se pudieron actualizar las cancelaciones. Pulsa Actualizar.')});}
  visibles(){return this.registros().filter(r=>this.filtro()==='todos'||r.estado==='SOLICITADA');}
  seleccionar(r:Cancelacion,accion:'aprobar'|'rechazar'){
    if(this.ocupado())return;this.seleccionado.set(r);this.accion.set(accion);this.nota.set('');this.error.set('');
    this.cantidades.set(Object.fromEntries(r.productos.map(p=>[p.iddetalle,''])));
  }
  cantidad(id:number,valor:string){this.cantidades.update(c=>({...c,[id]:valor}));}
  valido(){const r=this.seleccionado();if(!r||!this.nota().trim()||this.ocupado())return false;
    return this.nota().trim().length<=500&&(this.accion()==='rechazar'||r.productos.every(p=>{const v=this.cantidades()[p.iddetalle];return v!==''&&Number.isInteger(Number(v))&&Number(v)>=0&&Number(v)<=p.cantidad;}));}
  guardar(){const r=this.seleccionado();if(!this.admin()||!r||!this.valido())return;this.ocupado.set(true);this.error.set('');
    const solicitud=this.servicio.resolver(r.id,this.accion()==='aprobar',this.nota().trim(),r.productos.map(p=>({iddetalle:p.iddetalle,cantidad:Number(this.cantidades()[p.iddetalle])})));
    solicitud.pipe(takeUntilDestroyed(this.destroy),finalize(()=>this.ocupado.set(false))).subscribe({next:nuevo=>{this.registros.update(rs=>rs.map(x=>x.id===nuevo.id?nuevo:x));this.seleccionado.set(null);this.cambio.emit();},error:e=>this.error.set(e.error?.mensaje??'No se pudo guardar. Actualiza y revisa el estado antes de reintentar.')});}
  verFoto(r:Cancelacion){this.error.set('');this.servicio.evidencia(r.id).pipe(takeUntilDestroyed(this.destroy)).subscribe({next:b=>{this.cerrarFoto();this.foto.set(URL.createObjectURL(b));},error:()=>this.error.set('No se pudo abrir la evidencia.')});}
  cerrarFoto(){if(this.foto())URL.revokeObjectURL(this.foto());this.foto.set('');}
  preparado(r:Cancelacion){return r.productos.reduce((s,p)=>s+Number(p.preparados??0)*Number(p.precio),0);}
}
