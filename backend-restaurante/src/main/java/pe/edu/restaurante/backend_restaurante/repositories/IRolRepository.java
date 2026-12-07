package pe.edu.restaurante.backend_restaurante.repositories;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import pe.edu.restaurante.backend_restaurante.models.RolModel;

@Repository
public interface IRolRepository extends JpaRepository<RolModel, Integer> {

    boolean existsByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdrolNot(String nombre, Integer idrol);

    Optional<RolModel> findByNombreIgnoreCase(String nombre);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RolModel r WHERE UPPER(r.nombre) = 'ADMINISTRADOR'")
    Optional<RolModel> bloquearRolAdministrador();

    @Modifying
    @Query("DELETE FROM RolOpcionModel ro WHERE ro.id.idrol = :idrol")
    void eliminarAsignacionesDeOpciones(@Param("idrol") Integer idrol);

}
