package pe.edu.restaurante.backend_restaurante.services;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.edu.restaurante.backend_restaurante.repositories.IRolRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IUsuarioRepository;
import pe.edu.restaurante.backend_restaurante.models.RolModel;

@Service
public class RolService {

    private static final List<String> ROLES_BASE = List.of(
            "Administrador", "Mesero", "Cocinero", "Cajero");

    @Autowired
    private IRolRepository rolRepository;

    @Autowired
    private IUsuarioRepository usuarioRepository;

    public ArrayList<RolModel> listarRoles() {
        return new ArrayList<>(rolRepository.findAll());
    }

    public Optional<RolModel> listarRolPorId(Integer idrol) {
        return rolRepository.findById(idrol);
    }

    public RolModel nuevoRol(RolModel datos) {
        validarDatos(datos);

        if (rolRepository.existsByNombreIgnoreCase(datos.getNombre().trim())) {
            throw new IllegalStateException("Ya existe un rol con el nombre indicado.");
        }

        RolModel rol = new RolModel();
        rol.setNombre(datos.getNombre().trim());

        return rolRepository.save(rol);
    }

    public RolModel actualizarRol(Integer idrol, RolModel datos) {
        RolModel rol = rolRepository.findById(idrol)
                .orElseThrow(() -> new NoSuchElementException("Rol no encontrado."));

        validarDatos(datos);

        protegerRolBase(rol);

        if (rolRepository.existsByNombreIgnoreCaseAndIdrolNot(datos.getNombre().trim(), idrol)) {
            throw new IllegalStateException("Ya existe otro rol con el nombre indicado.");
        }

        rol.setNombre(datos.getNombre().trim());

        return rolRepository.save(rol);
    }

    @Transactional
    public void eliminarRol(Integer idrol) {
        RolModel rol = rolRepository.findById(idrol)
                .orElseThrow(() -> new NoSuchElementException("Rol no encontrado."));

        protegerRolBase(rol);

        if (usuarioRepository.existsByRoles_Idrol(idrol)) {
            throw new IllegalStateException("No se puede eliminar el rol porque tiene usuarios asignados.");
        }

        rolRepository.eliminarAsignacionesDeOpciones(idrol);
        rolRepository.deleteById(idrol);
    }

    private void protegerRolBase(RolModel rol) {
        boolean esBase = rol.getNombre() != null && ROLES_BASE.stream()
                .anyMatch(nombre -> nombre.equalsIgnoreCase(rol.getNombre()));

        if (esBase) {
            throw new IllegalStateException(
                    "El rol base \"" + rol.getNombre() + "\" no puede modificarse ni eliminarse: "
                            + "sostiene los permisos del sistema.");
        }
    }

    private void validarDatos(RolModel datos) {
        if (datos.getNombre() == null || datos.getNombre().isBlank()) {
            throw new IllegalArgumentException("El nombre del rol es obligatorio.");
        }
        if (datos.getNombre().trim().length() > 45) {
            throw new IllegalArgumentException("El nombre del rol debe tener como máximo 45 caracteres.");
        }
    }

}
