package pe.edu.restaurante.backend_restaurante.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import pe.edu.restaurante.backend_restaurante.models.CocineroModel;

@Repository
public interface ICocineroRepository extends JpaRepository<CocineroModel, Integer> {

}
