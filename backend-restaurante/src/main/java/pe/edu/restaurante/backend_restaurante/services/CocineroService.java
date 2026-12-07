package pe.edu.restaurante.backend_restaurante.services;

import java.util.ArrayList;
import java.util.NoSuchElementException;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.edu.restaurante.backend_restaurante.repositories.ICocineroRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IPedidoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IUsuarioRepository;
import pe.edu.restaurante.backend_restaurante.models.CocineroModel;
import pe.edu.restaurante.backend_restaurante.models.UsuarioModel;

@Service
public class CocineroService {

    @Autowired
    private ICocineroRepository cocineroRepository;

    @Autowired
    private IUsuarioRepository usuarioRepository;

    @Autowired
    private IPedidoRepository pedidoRepository;

    public ArrayList<CocineroModel> listarCocineros() {
        return new ArrayList<>(cocineroRepository.findAll());
    }

    public Optional<CocineroModel> listarCocineroPorId(Integer idcocinero) {
        return cocineroRepository.findById(idcocinero);
    }

    @Transactional
    public CocineroModel nuevoCocinero(CocineroModel datos) {
        Integer idusuario = datos.getUsuario() != null && datos.getUsuario().getIdusuario() != null
                ? datos.getUsuario().getIdusuario()
                : datos.getIdcocinero();

        if (idusuario == null) {
            throw new IllegalArgumentException("El identificador del usuario es obligatorio.");
        }

        UsuarioModel usuario = usuarioRepository.bloquearPorId(idusuario)
                .orElseThrow(() -> new IllegalArgumentException("El usuario indicado no existe."));

        if (usuario.getRoles().stream().noneMatch(rol -> "Cocinero".equalsIgnoreCase(rol.getNombre()))) {
            throw new IllegalArgumentException(
                    "El usuario debe tener el rol Cocinero para registrarse como cocinero.");
        }

        if (cocineroRepository.existsById(idusuario)) {
            throw new IllegalStateException("El usuario ya está registrado como cocinero.");
        }

        CocineroModel cocinero = new CocineroModel();
        cocinero.setUsuario(usuario);

        return cocineroRepository.save(cocinero);
    }

    public void eliminarCocinero(Integer idcocinero) {
        if (!cocineroRepository.existsById(idcocinero)) {
            throw new NoSuchElementException("Cocinero no encontrado.");
        }

        if (pedidoRepository.existsByCocinero_Idcocinero(idcocinero)) {
            throw new IllegalStateException("No se puede eliminar el cocinero porque tiene pedidos asociados.");
        }

        cocineroRepository.deleteById(idcocinero);
    }

}
