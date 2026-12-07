package pe.edu.restaurante.backend_restaurante.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import pe.edu.restaurante.backend_restaurante.models.CategoriaModel;

@Repository 
public interface ICategoriaRepository extends JpaRepository<CategoriaModel, Integer> {

}
