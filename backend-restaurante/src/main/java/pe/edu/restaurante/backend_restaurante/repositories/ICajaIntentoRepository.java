package pe.edu.restaurante.backend_restaurante.repositories;

import java.util.*;
import java.time.LocalDateTime;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import pe.edu.restaurante.backend_restaurante.models.*;

public interface ICajaIntentoRepository extends JpaRepository<CajaIntentoModel, String> {

}
