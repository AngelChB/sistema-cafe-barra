package pe.edu.restaurante.backend_restaurante.repositories;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import pe.edu.restaurante.backend_restaurante.models.ProductoModel;

@Repository
public interface IProductoRepository extends JpaRepository<ProductoModel, Integer> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM ProductoModel p WHERE p.idproducto = :idproducto")
    Optional<ProductoModel> bloquearPorId(@Param("idproducto") Integer idproducto);
}
