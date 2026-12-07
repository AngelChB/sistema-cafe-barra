package pe.edu.restaurante.backend_restaurante.repositories;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.restaurante.backend_restaurante.models.UsuarioRecuperacionModel;

@Repository
@Transactional
public class RecuperacionRepository {
    private final IUsuarioRecuperacionRepository repo;
    public RecuperacionRepository(IUsuarioRecuperacionRepository repo) { this.repo=repo; }
    public record Cuenta(int id,String correo) {}
    public Optional<Cuenta> buscar(String login) {
        return repo.findByUsuario_LoginAndVerificadoTrue(login).map(m->new Cuenta(m.getIdusuario(),m.getCorreo()));
    }
    public Optional<Cuenta> buscarSinVerificar(int id) {
        return repo.findByIdusuarioAndVerificadoFalse(id).map(m->new Cuenta(m.getIdusuario(),m.getCorreo()));
    }
    public boolean guardar(Cuenta cuenta,boolean verificado,String hash) {
        var m=repo.bloquear(cuenta.id()).orElse(null);var ahora=LocalDateTime.now(ZoneOffset.UTC);
        if(m==null||!m.getCorreo().equals(cuenta.correo())||m.getVerificado()!=verificado
            || m.getUltimoEnvio()!=null && m.getUltimoEnvio().isAfter(ahora.minusMinutes(1)))return false;
        m.setTokenHash(hash);m.setVence(ahora.plusMinutes(15));m.setUltimoEnvio(ahora);return true;
    }
    private boolean vigente(UsuarioRecuperacionModel m) {
        return m!=null&&m.getVence()!=null&&m.getVence().isAfter(LocalDateTime.now(ZoneOffset.UTC));
    }
    public Integer titular(String hash) {
        var m=repo.bloquearPorToken(hash).orElse(null);
        return vigente(m)&&Boolean.TRUE.equals(m.getVerificado())?m.getIdusuario():null;
    }
    public boolean consumir(int id,String hash) {
        var m=repo.bloquear(id).orElse(null);
        if(!vigente(m)||!Boolean.TRUE.equals(m.getVerificado())||!hash.equals(m.getTokenHash()))return false;
        m.setTokenHash(null);m.setVence(null);return true;
    }
    public boolean verificar(String hash) {
        var m=repo.bloquearPorToken(hash).orElse(null);
        if(!vigente(m)||Boolean.TRUE.equals(m.getVerificado()))return false;
        m.setVerificado(true);m.setTokenHash(null);m.setVence(null);m.setUltimoEnvio(null);return true;
    }
    public void invalidar(int id) {repo.bloquear(id).ifPresent(m->{m.setTokenHash(null);m.setVence(null);});}
    public void falloEnvio(int id, String hash) {
        repo.bloquear(id).filter(m -> hash.equals(m.getTokenHash())).ifPresent(m -> {
            m.setTokenHash(null);m.setVence(null);m.setUltimoEnvio(null);
        });
    }
}
