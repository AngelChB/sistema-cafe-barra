package pe.edu.restaurante.backend_restaurante.services;

import java.time.LocalDateTime;
import java.util.*;
import pe.edu.restaurante.backend_restaurante.dto.CancelacionDatos.*;
import pe.edu.restaurante.backend_restaurante.repositories.CancelacionRepository;
import pe.edu.restaurante.backend_restaurante.security.UsuarioPrincipal;

class CancelacionesMemoria extends CancelacionRepository {
    final Map<Long, Registro> registros = new LinkedHashMap<>();
    private final Map<Long, byte[]> fotos = new HashMap<>();
    CancelacionesMemoria() { super(null); }
    @Override public boolean pendiente(int pedido) {
        return registros.values().stream().anyMatch(r -> r.idpedido() == pedido && r.estado().equals("SOLICITADA"));
    }
    @Override public List<Integer> pausados() {
        return registros.values().stream().filter(r -> r.estado().equals("SOLICITADA")).map(Registro::idpedido).toList();
    }
    @Override public List<Registro> listar() { return new ArrayList<>(registros.values()); }
    @Override public Optional<Registro> buscar(long id) { return Optional.ofNullable(registros.get(id)); }
    @Override public long crear(int pedido, String cliente, Integer mesa, String anterior, String motivo,
            int usuario, List<Linea> productos, byte[] foto) {
        long id = registros.size() + 1L;
        registros.put(id, new Registro(id, pedido, cliente, mesa, anterior, "SOLICITADA", motivo,
                UsuarioPrincipal.actual().getNombre(), LocalDateTime.now(), null, null, null, productos, foto != null));
        if (foto != null) fotos.put(id, foto);
        return id;
    }
    @Override public void resolver(long id, int usuario, boolean aprobar, String nota, List<Linea> productos) {
        var r = registros.get(id);
        registros.put(id, new Registro(id, r.idpedido(), r.cliente(), r.mesa(), r.estadoAnterior(),
                aprobar ? "CANCELADA" : "RECHAZADA", r.motivo(), r.solicitadoPor(), r.fecha(),
                UsuarioPrincipal.actual().getNombre(), LocalDateTime.now(), nota, productos, r.evidencia()));
    }
    @Override public byte[] evidencia(long id) { return fotos.get(id); }
}
