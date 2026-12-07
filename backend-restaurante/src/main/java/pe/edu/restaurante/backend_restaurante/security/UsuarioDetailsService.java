package pe.edu.restaurante.backend_restaurante.security;

import java.util.List;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.edu.restaurante.backend_restaurante.repositories.IOpcionRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IUsuarioRepository;
import pe.edu.restaurante.backend_restaurante.dto.OpcionSesion;
import pe.edu.restaurante.backend_restaurante.models.UsuarioModel;

@Service
public class UsuarioDetailsService implements UserDetailsService {

    private final IUsuarioRepository usuarioRepository;
    private final IOpcionRepository opcionRepository;

    public UsuarioDetailsService(IUsuarioRepository usuarioRepository, IOpcionRepository opcionRepository) {
        this.usuarioRepository = usuarioRepository;
        this.opcionRepository = opcionRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String login) throws UsernameNotFoundException {
        if (login == null || login.isBlank()) {
            throw new UsernameNotFoundException("Credenciales inválidas.");
        }

        UsuarioModel usuario = usuarioRepository.findByLogin(login.trim())
                .orElseThrow(() -> new UsernameNotFoundException("Credenciales inválidas."));
        List<OpcionSesion> opciones = usuario.getRoles().isEmpty()
                ? List.of() : opcionRepository.buscarPorUsuario(usuario.getIdusuario());
        return UsuarioPrincipal.desde(usuario, opciones);
    }
}
