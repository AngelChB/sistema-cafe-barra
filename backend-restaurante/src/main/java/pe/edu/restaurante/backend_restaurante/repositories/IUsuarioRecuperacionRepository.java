package pe.edu.restaurante.backend_restaurante.repositories;

import java.util.*;
import java.time.LocalDateTime;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import pe.edu.restaurante.backend_restaurante.models.*;

public interface IUsuarioRecuperacionRepository extends JpaRepository<UsuarioRecuperacionModel, Integer> {
    boolean existsByCorreoIgnoreCaseAndIdusuarioNot(String correo, Integer id);
    Optional<UsuarioRecuperacionModel> findByUsuario_LoginAndVerificadoTrue(String login);
    Optional<UsuarioRecuperacionModel> findByIdusuarioAndVerificadoFalse(Integer id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from UsuarioRecuperacionModel r where r.idusuario=:id")
    Optional<UsuarioRecuperacionModel> bloquear(Integer id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from UsuarioRecuperacionModel r where r.tokenHash=:hash")
    Optional<UsuarioRecuperacionModel> bloquearPorToken(String hash);
}
