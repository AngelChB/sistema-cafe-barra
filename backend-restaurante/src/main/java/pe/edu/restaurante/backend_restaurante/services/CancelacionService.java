package pe.edu.restaurante.backend_restaurante.services;

import java.util.*;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.multipart.MultipartFile;
import pe.edu.restaurante.backend_restaurante.dto.CancelacionDatos.*;
import pe.edu.restaurante.backend_restaurante.models.*;
import pe.edu.restaurante.backend_restaurante.repositories.*;
import pe.edu.restaurante.backend_restaurante.security.UsuarioPrincipal;

@Service
@Transactional(isolation=Isolation.READ_COMMITTED)
public class CancelacionService {
    @org.springframework.beans.factory.annotation.Autowired private CuentaMesaService cuentas;
    private final CancelacionRepository repo;
    private final IPedidoRepository pedidos;
    private final IPagoRepository pagos;
    private final IEstadoPedidoRepository estados;
    private final IPedidoEstadoRepository historial;
    private final IUsuarioRepository usuarios;
    private final IzipayIntentoRepository intentos;
    private final MesaService mesas;
    private final CajaService caja;
    public CancelacionService(CancelacionRepository repo,IPedidoRepository pedidos,IPagoRepository pagos,
            IEstadoPedidoRepository estados,IPedidoEstadoRepository historial,IUsuarioRepository usuarios,
            IzipayIntentoRepository intentos,MesaService mesas,CajaService caja) {
        this.repo=repo;this.pedidos=pedidos;this.pagos=pagos;this.estados=estados;this.historial=historial;
        this.usuarios=usuarios;this.intentos=intentos;this.mesas=mesas;this.caja=caja;
    }
    private UsuarioPrincipal autor(boolean admin) {
        var u=UsuarioPrincipal.actual();
        if(u==null || !(u.getRoles().contains("ADMINISTRADOR") || !admin&&u.getRoles().contains("MESERO")))
            throw new AccessDeniedException(admin?"Solo el administrador puede autorizar esta acción.":"Solo un mesero o administrador puede solicitar la cancelación.");
        return u;
    }
    private String texto(String texto,int max) {
        String t=texto==null?"":texto.strip();
        if(t.isBlank()||t.length()>max)throw new IllegalArgumentException("Escribe un motivo o referencia de hasta "+max+" caracteres.");
        return t;
    }
    private PedidoModel bloquear(int id) {
        var p=cuentas==null ? pedidos.findByIdForUpdate(id).orElseThrow(()->new NoSuchElementException("Pedido no encontrado.")) : cuentas.bloquearPedido(id);
        if(cuentas!=null) cuentas.exigirSinPagoEnCurso(p);
        return p;
    }
    private Registro buscar(long id) { return repo.buscar(id).orElseThrow(()->new NoSuchElementException("Cancelación no encontrada.")); }
    public List<Registro> listar() { autor(false);return repo.listar(); }
    public List<Integer> pausados() { return repo.pausados(); }

    public static byte[] validarFoto(MultipartFile foto) {
        if(foto==null || foto.isEmpty())return null;
        if(foto.getSize()>5*1024*1024)throw new IllegalArgumentException("La foto debe pesar hasta 5 MB.");
        try(var entrada=ImageIO.createImageInputStream(new ByteArrayInputStream(foto.getBytes()))) {
            var lectores=ImageIO.getImageReaders(entrada);
            if(!lectores.hasNext())throw new IllegalArgumentException("Adjunta una foto JPG o PNG válida.");
            var lector=lectores.next();
            try {
                String formato=lector.getFormatName();
                if(!formato.equalsIgnoreCase("JPEG")&&!formato.equalsIgnoreCase("PNG"))throw new IllegalArgumentException("Adjunta una foto JPG o PNG.");
                lector.setInput(entrada);
                int ancho=lector.getWidth(0),alto=lector.getHeight(0);
                if(ancho<=0||alto<=0||(long)ancho*alto>20000000)throw new IllegalArgumentException("La foto es demasiado grande. Usa una de hasta 20 megapíxeles.");
                var imagen=lector.read(0);
                double escala=Math.min(1,1600.0/Math.max(ancho,alto));
                var reducida=new java.awt.image.BufferedImage(Math.max(1,(int)(ancho*escala)),Math.max(1,(int)(alto*escala)),java.awt.image.BufferedImage.TYPE_INT_RGB);
                var g=reducida.createGraphics();try{g.drawImage(imagen,0,0,reducida.getWidth(),reducida.getHeight(),null);}finally{g.dispose();}
                var salida=new ByteArrayOutputStream();ImageIO.write(reducida,"png",salida);
                if(salida.size()>8*1024*1024)throw new IllegalArgumentException("Reduce el tamaño de la foto.");
                return salida.toByteArray();
            } finally { lector.dispose(); }
        } catch(java.io.IOException e) { throw new IllegalArgumentException("No se pudo leer la foto. Usa JPG o PNG."); }
    }
    public Registro solicitar(int id,String motivo,MultipartFile foto) {
        var u=autor(false);String razon=texto(motivo,500);byte[] evidencia=validarFoto(foto);
        caja.bloquear();var p=bloquear(id);
        String anterior=p.getEstado().getNombre().toUpperCase(Locale.ROOT);
        if("CANCELADO".equals(anterior))throw new IllegalStateException("El pedido ya se encuentra cancelado.");
        validarSinPago(p);
        if(!List.of("POR_CONFIRMAR","PENDIENTE","EN_PREPARACION","LISTO","EN_CAMINO","ENTREGADO").contains(anterior))throw new IllegalStateException("El estado no permite cancelar el pedido.");
        if(intentos.hayPagoActivo(id))throw new IllegalStateException("Comprueba primero el resultado del pago Izipay pendiente con Caja.");
        if(repo.pendiente(id))throw new IllegalStateException("Este pedido ya tiene una solicitud de cancelación pendiente.");
        var lineas=p.getDetalles().stream().map(d->new Linea(d.getIddetalle(),d.getProducto().getNombre(),d.getCantidad(),d.getPrecioUnitario(),null)).toList();
        long nuevo=repo.crear(id,p.getCliente()==null?"Sin cliente":p.getCliente().getNombre(),p.getMesa()==null?null:p.getMesa().getNumero(),anterior,razon,u.getIdusuario(),lineas,evidencia);
        if(List.of("POR_CONFIRMAR","PENDIENTE").contains(anterior)&&!pagos.existsByPedido_Idpedido(id)) {
            finalizar(p,nuevo,u,"Cancelación antes de preparar.",lineas.stream().map(l->new Linea(l.iddetalle(),l.producto(),l.cantidad(),l.precio(),0)).toList());
        }
        return buscar(nuevo);
    }
    public Registro resolver(long id,Decision decision) {
        var u=autor(true);if(decision==null||decision.aprobar()==null)throw new IllegalArgumentException("Indica la decisión.");
        String nota=texto(decision.nota(),500);caja.bloquear();var previo=buscar(id);var p=bloquear(previo.idpedido());var r=buscar(id);
        if(!"SOLICITADA".equals(r.estado()))throw new IllegalStateException("La solicitud ya fue resuelta. Actualiza la lista.");
        if(!p.getEstado().getNombre().equalsIgnoreCase(r.estadoAnterior()))throw new IllegalStateException("El estado del pedido cambió. Revisa la solicitud.");
        if(intentos.hayPagoActivo(p.getIdpedido()))throw new IllegalStateException("Hay un pago Izipay pendiente. Comprueba su resultado antes de resolver.");
        if(!decision.aprobar())repo.resolver(id,u.getIdusuario(),false,nota,r.productos());
        else {
            var cantidades=new HashMap<Integer,Integer>();
            if(decision.preparados()==null)throw new IllegalArgumentException("Registra cuántas unidades se prepararon de cada producto.");
            for(var linea:decision.preparados()) {
                if(linea==null||linea.iddetalle()==null||linea.cantidad()==null||cantidades.put(linea.iddetalle(),linea.cantidad())!=null)
                    throw new IllegalArgumentException("Revisa los productos preparados.");
            }
            if(cantidades.size()!=r.productos().size())throw new IllegalArgumentException("Completa todos los productos preparados.");
            var lineas=new ArrayList<Linea>();
            for(var l:r.productos()) {
                Integer qty=cantidades.get(l.iddetalle());
                if(qty==null||qty<0||qty>l.cantidad())throw new IllegalArgumentException("La cantidad preparada debe estar entre cero y la cantidad pedida.");
                lineas.add(new Linea(l.iddetalle(),l.producto(),l.cantidad(),l.precio(),qty));
            }
            finalizar(p,id,u,nota,lineas);
        }
        return buscar(id);
    }
    private void validarSinPago(PedidoModel p) {
        if ("PAGADO".equalsIgnoreCase(p.getEstado().getNombre()) || pagos.existsByPedido_Idpedido(p.getIdpedido()))
            throw new IllegalStateException("No se puede cancelar un pedido pagado o con pagos registrados.");
    }
    private void finalizar(PedidoModel p,long id,UsuarioPrincipal u,String nota,List<Linea> productos) {
        validarSinPago(p);
        var estado=estados.findByNombreIgnoreCase("CANCELADO").orElseThrow(()->new IllegalStateException("Falta el estado CANCELADO."));
        mesas.bloquearMesas(p.getMesa());p.setEstado(estado);pedidos.save(p);
        var h=new PedidoEstadoModel();h.setPedido(p);h.setEstado(estado);h.setFecha(java.time.LocalDateTime.now());h.setUsuario(usuarios.getReferenceById(u.getIdusuario()));h.setMesero(p.getMesero());historial.save(h);
        repo.resolver(id,u.getIdusuario(),true,nota,productos);mesas.actualizarOcupacion(p.getMesa());
    }
    public byte[] evidencia(long id) {autor(false);buscar(id);byte[] foto=repo.evidencia(id);if(foto==null)throw new NoSuchElementException("No se adjuntó una foto.");return foto;}
}
