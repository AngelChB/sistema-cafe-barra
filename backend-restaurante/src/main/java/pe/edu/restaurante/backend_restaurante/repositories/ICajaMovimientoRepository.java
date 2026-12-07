package pe.edu.restaurante.backend_restaurante.repositories;

import java.util.*;
import java.time.LocalDateTime;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import pe.edu.restaurante.backend_restaurante.models.*;

public interface ICajaMovimientoRepository extends JpaRepository<CajaMovimientoModel, Long> {
    @EntityGraph(attributePaths="usuario")
    List<CajaMovimientoModel> findByTurno_IdOrderByIdDesc(Long turno);
}
