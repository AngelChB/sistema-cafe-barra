package pe.edu.restaurante.backend_restaurante.repositories;

import java.time.LocalDateTime;
import java.util.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.restaurante.backend_restaurante.models.*;
import pe.edu.restaurante.backend_restaurante.dto.CancelacionDatos.*;
import tools.jackson.databind.json.JsonMapper;

@Repository
@Transactional
public class CancelacionRepository {
    private final IPedidoCancelacionRepository repo;
    @PersistenceContext private EntityManager em;
    private final JsonMapper json=JsonMapper.builder().build();
    public CancelacionRepository(IPedidoCancelacionRepository repo) { this.repo=repo; }
    private Registro datos(PedidoCancelacionModel m) {
        return new Registro(m.getId(),m.getPedido().getIdpedido(),m.getCliente(),m.getMesa(),m.getEstadoAnterior(),
            m.getEstado(),m.getMotivo(),m.getSolicitadoPor().getNombre(),m.getFecha(),
            m.getResueltoPor()==null?null:m.getResueltoPor().getNombre(),m.getResuelto(),m.getNota(),
            Arrays.asList(json.readValue(m.getProductosJson(),Linea[].class)),m.getEvidencia()!=null);
    }
    public boolean pendiente(int pedido) { return repo.existsByActivo(pedido); }
    public List<Integer> pausados() { return repo.pausados(); }
    public List<Registro> listar() { return repo.listar().stream().map(this::datos).toList(); }
    public Optional<Registro> buscar(long id) { return repo.findById(id).map(this::datos); }
    public long crear(int pedido,String cliente,Integer mesa,String anterior,String motivo,int usuario,List<Linea> productos,byte[] evidencia) {
        var m=new PedidoCancelacionModel();m.setPedido(em.getReference(PedidoModel.class,pedido));m.setActivo(pedido);
        m.setCliente(cliente);m.setMesa(mesa);m.setEstadoAnterior(anterior);m.setEstado("SOLICITADA");m.setMotivo(motivo);
        m.setSolicitadoPor(em.getReference(UsuarioModel.class,usuario));m.setFecha(LocalDateTime.now());
        m.setProductosJson(json.writeValueAsString(productos));m.setEvidencia(evidencia);return repo.saveAndFlush(m).getId();
    }
    public void resolver(long id,int usuario,boolean aprobar,String nota,List<Linea> productos) {
        var m=repo.findById(id).orElseThrow();
        if(!"SOLICITADA".equals(m.getEstado()))throw new IllegalStateException("La solicitud ya fue resuelta.");
        m.setActivo(null);m.setEstado(aprobar?"CANCELADA":"RECHAZADA");m.setResueltoPor(em.getReference(UsuarioModel.class,usuario));
        m.setResuelto(LocalDateTime.now());m.setNota(nota);m.setProductosJson(json.writeValueAsString(productos));repo.flush();
    }
    public byte[] evidencia(long id) { return repo.findById(id).map(PedidoCancelacionModel::getEvidencia).orElse(null); }
}
