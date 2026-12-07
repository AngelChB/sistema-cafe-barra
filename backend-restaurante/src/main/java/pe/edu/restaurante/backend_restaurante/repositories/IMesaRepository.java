package pe.edu.restaurante.backend_restaurante.repositories;

import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import pe.edu.restaurante.backend_restaurante.models.MesaModel;

@Repository
public interface IMesaRepository extends JpaRepository<MesaModel, Integer> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from MesaModel m where m.idmesa = :idmesa")
    Optional<MesaModel> findByIdForUpdate(@Param("idmesa") Integer idmesa);

    @Modifying
    @Query("update MesaModel m set m.estado = :estado where m.idmesa = :idmesa")
    int actualizarEstadoOcupacion(@Param("idmesa") Integer idmesa, @Param("estado") String estado);

    Optional<MesaModel> findByNumero(Integer numero);

    boolean existsByNumero(Integer numero);

    boolean existsByNumeroAndIdmesaNot(Integer numero, Integer idmesa);

}
