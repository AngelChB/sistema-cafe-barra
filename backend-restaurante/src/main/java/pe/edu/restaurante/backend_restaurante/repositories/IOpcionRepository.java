package pe.edu.restaurante.backend_restaurante.repositories;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import pe.edu.restaurante.backend_restaurante.dto.OpcionSesion;
import pe.edu.restaurante.backend_restaurante.models.OpcionModel;

public interface IOpcionRepository extends JpaRepository<OpcionModel, Integer> {

    @Query("""
            SELECT new pe.edu.restaurante.backend_restaurante.dto.OpcionSesion(
                o.idopcion, o.nombre, o.endpoint, MIN(ro.orden))
            FROM RolOpcionModel ro JOIN OpcionModel o ON o.idopcion = ro.id.idopcion
            WHERE ro.id.idrol IN (
                SELECT r.idrol FROM UsuarioModel u JOIN u.roles r WHERE u.idusuario = :idusuario
            )
            GROUP BY o.idopcion, o.nombre, o.endpoint
            ORDER BY CASE WHEN MIN(ro.orden) IS NULL THEN 1 ELSE 0 END, MIN(ro.orden), o.idopcion
            """)
    List<OpcionSesion> buscarPorUsuario(@Param("idusuario") Integer idusuario);
}
