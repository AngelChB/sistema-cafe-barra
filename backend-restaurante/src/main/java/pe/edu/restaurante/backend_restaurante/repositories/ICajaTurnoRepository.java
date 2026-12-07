package pe.edu.restaurante.backend_restaurante.repositories;

import java.util.*;
import java.time.LocalDateTime;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import pe.edu.restaurante.backend_restaurante.models.*;

public interface ICajaTurnoRepository extends JpaRepository<CajaTurnoModel, Long> {
    @EntityGraph(attributePaths={"abiertoPor","cerradoPor"})
    Optional<CajaTurnoModel> findByActivo(Integer activo);
    @EntityGraph(attributePaths={"abiertoPor","cerradoPor"})
    List<CajaTurnoModel> findTop30ByActivoIsNullOrderByIdDesc();
}
