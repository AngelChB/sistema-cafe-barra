package pe.edu.restaurante.backend_restaurante.repositories;

import java.util.*;
import java.time.LocalDateTime;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import pe.edu.restaurante.backend_restaurante.models.*;

public interface ICajaCobroRepository extends JpaRepository<CajaCobroModel, Integer> {
    List<CajaCobroModel> findByTurno_Id(Long turno);
}
