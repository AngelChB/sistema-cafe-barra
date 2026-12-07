package pe.edu.restaurante.backend_restaurante.repositories;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import pe.edu.restaurante.backend_restaurante.models.UsuarioModel;

@Repository
public interface IUsuarioRepository extends JpaRepository<UsuarioModel, Integer> {

    @Query("SELECT DISTINCT u FROM UsuarioModel u LEFT JOIN FETCH u.roles WHERE u.login = :login")
    Optional<UsuarioModel> findByLogin(@Param("login") String login);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM UsuarioModel u WHERE u.idusuario = :idusuario")
    Optional<UsuarioModel> bloquearPorId(@Param("idusuario") Integer idusuario);

    boolean existsByLogin(String login);

    boolean existsByLoginAndIdusuarioNot(String login, Integer idusuario);

    boolean existsByRoles_Idrol(Integer idrol);

    boolean existsByRoles_NombreIgnoreCaseAndIdusuarioNot(String nombre, Integer idusuario);

    @Query("SELECT DISTINCT u FROM UsuarioModel u LEFT JOIN FETCH u.roles ORDER BY u.idusuario")
    List<UsuarioModel> buscarTodosConRoles();

    @Query("SELECT DISTINCT u FROM UsuarioModel u LEFT JOIN FETCH u.roles WHERE u.idusuario = :idusuario")
    Optional<UsuarioModel> buscarPorIdConRoles(@Param("idusuario") Integer idusuario);
}
