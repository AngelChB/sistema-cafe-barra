package pe.edu.restaurante.backend_restaurante.services;

import java.util.ArrayList;
import java.util.NoSuchElementException;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.edu.restaurante.backend_restaurante.repositories.IMeseroRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IPedidoEstadoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IPedidoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IUsuarioRepository;
import pe.edu.restaurante.backend_restaurante.models.MeseroModel;
import pe.edu.restaurante.backend_restaurante.models.UsuarioModel;

@Service
public class MeseroService {

    @Autowired
    private IMeseroRepository meseroRepository;

    @Autowired
    private IUsuarioRepository usuarioRepository;

    @Autowired
    private IPedidoRepository pedidoRepository;

    @Autowired
    private IPedidoEstadoRepository pedidoEstadoRepository;

    public ArrayList<MeseroModel> listarMeseros() {
        return new ArrayList<>(meseroRepository.findAll());
    }

    public Optional<MeseroModel> listarMeseroPorId(Integer idmesero) {
        return meseroRepository.findById(idmesero);
    }

    @Transactional
    public MeseroModel nuevoMesero(MeseroModel datos) {
        Integer idusuario = datos.getUsuario() != null && datos.getUsuario().getIdusuario() != null
                ? datos.getUsuario().getIdusuario()
                : datos.getIdmesero();

        if (idusuario == null) {
            throw new IllegalArgumentException("El identificador del usuario es obligatorio.");
        }

        UsuarioModel usuario = usuarioRepository.bloquearPorId(idusuario)
                .orElseThrow(() -> new IllegalArgumentException("El usuario indicado no existe."));

        if (usuario.getRoles().stream().noneMatch(rol -> "Mesero".equalsIgnoreCase(rol.getNombre()))) {
            throw new IllegalArgumentException(
                    "El usuario debe tener el rol Mesero para registrarse como mesero.");
        }

        if (meseroRepository.existsById(idusuario)) {
            throw new IllegalStateException("El usuario ya está registrado como mesero.");
        }

        MeseroModel mesero = new MeseroModel();
        mesero.setUsuario(usuario);

        return meseroRepository.save(mesero);
    }

    public void eliminarMesero(Integer idmesero) {
        if (!meseroRepository.existsById(idmesero)) {
            throw new NoSuchElementException("Mesero no encontrado.");
        }

        if (pedidoRepository.existsByMesero_Idmesero(idmesero)
                || pedidoEstadoRepository.existsByMesero_Idmesero(idmesero)) {
            throw new IllegalStateException("No se puede eliminar el mesero porque tiene pedidos o historial asociado.");
        }

        meseroRepository.deleteById(idmesero);
    }

}
