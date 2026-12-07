package pe.edu.restaurante.backend_restaurante.repositories;

import java.util.*;
import java.time.LocalDateTime;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import pe.edu.restaurante.backend_restaurante.models.*;

public interface ICajaControlRepository extends JpaRepository<CajaControlModel, Integer> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CajaControlModel c where c.id=1")
    Optional<CajaControlModel> bloquear();
}
