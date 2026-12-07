package pe.edu.restaurante.backend_restaurante.repositories;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import pe.edu.restaurante.backend_restaurante.models.ClienteModel;

@Repository
public interface IClienteRepository extends JpaRepository<ClienteModel, Integer> {

    boolean existsByDni(String dni);

    boolean existsByDniAndIdclienteNot(String dni, Integer idcliente);

    Optional<ClienteModel> findByDni(String dni);

    @Modifying
    @Query(value = "INSERT INTO cliente(nombre, dni) VALUES (:nombre, :dni) "
            + "ON DUPLICATE KEY UPDATE idcliente = idcliente", nativeQuery = true)
    void registrarClienteQr(@Param("nombre") String nombre, @Param("dni") String dni);

}
