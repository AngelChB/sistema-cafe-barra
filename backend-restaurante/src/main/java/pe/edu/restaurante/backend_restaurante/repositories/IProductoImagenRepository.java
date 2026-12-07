package pe.edu.restaurante.backend_restaurante.repositories;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import pe.edu.restaurante.backend_restaurante.models.ProductoImagenModel;

public interface IProductoImagenRepository extends JpaRepository<ProductoImagenModel, Integer> {

    interface ImagenPrincipal {
        Integer getIdproducto();
        String getUrlimg();
    }

    @Query("""
            SELECT i.producto.idproducto AS idproducto, i.urlimg AS urlimg
            FROM ProductoImagenModel i
            WHERE i.producto.idproducto IN :ids
              AND i.id = (SELECT MIN(f.id) FROM ProductoImagenModel f WHERE f.producto = i.producto)
            """)
    List<ImagenPrincipal> buscarImagenesPrincipales(Collection<Integer> ids);

    Optional<ProductoImagenModel> findFirstByProducto_IdproductoOrderByIdAsc(Integer idproducto);

    void deleteByProducto_Idproducto(Integer idproducto);
}
