package pe.edu.restaurante.backend_restaurante.services;

import java.util.Locale;
import java.util.NoSuchElementException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.restaurante.backend_restaurante.models.UsuarioRecuperacionModel;
import pe.edu.restaurante.backend_restaurante.repositories.IUsuarioRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IUsuarioRecuperacionRepository;
import pe.edu.restaurante.backend_restaurante.security.UsuarioPrincipal;

@Service
@Transactional
public class CorreoCuentaService {
    private final IUsuarioRepository usuarios;
    private final IUsuarioRecuperacionRepository correos;
    private final RecuperacionService recuperacion;

    public record Datos(String correo, boolean verificado) {}

    public CorreoCuentaService(IUsuarioRepository usuarios, IUsuarioRecuperacionRepository correos,
            RecuperacionService recuperacion) {
        this.usuarios = usuarios;
        this.correos = correos;
        this.recuperacion = recuperacion;
    }

    private void administrador() {
        var actual = UsuarioPrincipal.actual();
        if (actual == null || !actual.getRoles().contains("ADMINISTRADOR"))
            throw new AccessDeniedException("Solo el administrador puede configurar correos de recuperación.");
    }

    public Datos consultar(int id) {
        administrador();
        if (!usuarios.existsById(id)) throw new NoSuchElementException("Usuario no encontrado.");
        return correos.findById(id).map(this::datos).orElse(new Datos("", false));
    }

    public Datos guardar(int id, String correo) {
        administrador();
        String direccion = correo == null ? "" : correo.strip().toLowerCase(Locale.ROOT);
        if (direccion.length() > 254 || !direccion.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))
            throw new IllegalArgumentException("Escribe un correo electrónico válido de hasta 254 caracteres.");
        var usuario = usuarios.bloquearPorId(id).orElseThrow(() -> new NoSuchElementException("Usuario no encontrado."));
        if (correos.existsByCorreoIgnoreCaseAndIdusuarioNot(direccion, id))
            throw new IllegalArgumentException("Ese correo ya está asociado a otra cuenta.");
        var registro = correos.bloquear(id).orElseGet(() -> {
            var nuevo = new UsuarioRecuperacionModel();
            nuevo.setUsuario(usuario);
            return nuevo;
        });
        if (!direccion.equals(registro.getCorreo())) {
            registro.setCorreo(direccion);
            registro.setVerificado(false);
            registro.setTokenHash(null);
            registro.setVence(null);
            registro.setUltimoEnvio(null);
        }
        return datos(correos.saveAndFlush(registro));
    }

    public void enviarVerificacion(int id) {
        administrador();
        var estado = consultar(id);
        if (estado.correo().isBlank()) throw new IllegalArgumentException("Guarda primero el correo de esta cuenta.");
        if (estado.verificado()) throw new IllegalArgumentException("El correo ya está verificado.");
        recuperacion.solicitarVerificacion(id);
    }

    private Datos datos(UsuarioRecuperacionModel registro) {
        return new Datos(registro.getCorreo(), Boolean.TRUE.equals(registro.getVerificado()));
    }
}
