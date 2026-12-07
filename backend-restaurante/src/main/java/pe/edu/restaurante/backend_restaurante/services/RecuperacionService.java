package pe.edu.restaurante.backend_restaurante.services;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.edu.restaurante.backend_restaurante.repositories.IUsuarioRepository;
import pe.edu.restaurante.backend_restaurante.repositories.RecuperacionRepository;
import pe.edu.restaurante.backend_restaurante.repositories.RecuperacionRepository.Cuenta;
import pe.edu.restaurante.backend_restaurante.dto.UsuarioClave;

@Service
public class RecuperacionService {
    private final RecuperacionRepository repositorio;
    private final IUsuarioRepository usuarios;
    private final UsuarioService usuarioService;
    private final CorreoRecuperacion correo;
    private final TaskExecutor envios;
    private final SecureRandom aleatorio = new SecureRandom();

    public RecuperacionService(RecuperacionRepository repositorio, IUsuarioRepository usuarios,
            UsuarioService usuarioService, CorreoRecuperacion correo,
            @Qualifier("applicationTaskExecutor") TaskExecutor envios) {
        this.repositorio = repositorio;
        this.usuarios = usuarios;
        this.usuarioService = usuarioService;
        this.correo = correo;
        this.envios = envios;
    }

    public void solicitar(String login) {
        correo.comprobarConfiguracion();
        if (login != null && !login.isBlank() && login.trim().length() <= 45) {
            envios.execute(() -> repositorio.buscar(login.trim()).ifPresent(cuenta -> enviar(cuenta, false)));
        }
    }

    public void solicitarVerificacion(int id) {
        correo.comprobarConfiguracion();
        envios.execute(() -> repositorio.buscarSinVerificar(id).ifPresent(cuenta -> enviar(cuenta, true)));
    }

    private void enviar(Cuenta cuenta, boolean verificar) {
        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        if (!repositorio.guardar(cuenta, !verificar, hash(token))) return;
        try {
            correo.enviar(cuenta.correo(), token, verificar);
        } catch (IOException | InterruptedException e) {
            repositorio.falloEnvio(cuenta.id(), hash(token));
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            LoggerFactory.getLogger(RecuperacionService.class).warn("Falló el envío de recuperación de RESTAURANTE.");
        }
    }

    public void verificar(String token) {
        if (!repositorio.verificar(hash(token))) throw enlaceInvalido();
    }

    @Transactional
    public void restablecer(String token, String clave) {
        String hash = hash(token);
        Integer id = repositorio.titular(hash);
        if (id == null || usuarios.bloquearPorId(id).isEmpty() || !repositorio.consumir(id, hash)) {
            throw enlaceInvalido();
        }
        usuarioService.restablecerClave(id, new UsuarioClave(clave));
    }

    private static String hash(String token) {
        if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) throw enlaceInvalido();
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible.", e);
        }
    }

    private static IllegalArgumentException enlaceInvalido() {
        return new IllegalArgumentException("El enlace no es válido, venció o ya fue usado.");
    }
}
