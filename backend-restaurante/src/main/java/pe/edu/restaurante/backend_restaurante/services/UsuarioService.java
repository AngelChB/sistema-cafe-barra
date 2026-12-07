package pe.edu.restaurante.backend_restaurante.services;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pe.edu.restaurante.backend_restaurante.repositories.ICocineroRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IMeseroRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IPedidoEstadoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IRolRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IUsuarioRepository;
import pe.edu.restaurante.backend_restaurante.repositories.RecuperacionRepository;
import pe.edu.restaurante.backend_restaurante.dto.UsuarioClave;
import pe.edu.restaurante.backend_restaurante.dto.UsuarioEdicion;
import pe.edu.restaurante.backend_restaurante.dto.UsuarioNuevo;
import pe.edu.restaurante.backend_restaurante.dto.UsuarioRespuesta;
import pe.edu.restaurante.backend_restaurante.models.CocineroModel;
import pe.edu.restaurante.backend_restaurante.models.MeseroModel;
import pe.edu.restaurante.backend_restaurante.models.RolModel;
import pe.edu.restaurante.backend_restaurante.models.UsuarioModel;
import pe.edu.restaurante.backend_restaurante.security.UsuarioPrincipal;

import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class UsuarioService {

    private static final Pattern PATRON_USUARIO = Pattern.compile("^[a-zA-Z0-9._-]{4,45}$");

    private static final int CLAVE_MINIMA = 8;
    private static final int CLAVE_MAXIMA = 72;

    private static final String ROL_ADMINISTRADOR = "Administrador";

    @Autowired
    private IUsuarioRepository usuarioRepository;

    @Autowired
    private IRolRepository rolRepository;

    @Autowired
    private IMeseroRepository meseroRepository;

    @Autowired
    private ICocineroRepository cocineroRepository;

    @Autowired
    private IPedidoEstadoRepository pedidoEstadoRepository;

    @Autowired
    private ClaveService claveService;

    @Autowired
    private RecuperacionRepository recuperacionRepository;

    @Autowired
    private SessionRegistry registroSesiones;

    @Transactional(readOnly = true)
    public ArrayList<UsuarioRespuesta> listarRespuestas() {
        return usuarioRepository.buscarTodosConRoles().stream()
                .map(UsuarioRespuesta::desde)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    @Transactional(readOnly = true)
    public Optional<UsuarioRespuesta> listarRespuestaPorId(Integer idusuario) {
        return usuarioRepository.buscarPorIdConRoles(idusuario).map(UsuarioRespuesta::desde);
    }

    @Transactional
    public UsuarioRespuesta registrarUsuario(UsuarioNuevo datos) {
        Set<RolModel> roles = resolverRoles(datos.idrol(), datos.idroles());
        return UsuarioRespuesta.desde(alta(datos.nombre(), datos.login(), datos.clave(), roles));
    }

    @Transactional
    public UsuarioRespuesta actualizarUsuario(Integer idusuario, UsuarioEdicion datos) {
        rolRepository.bloquearRolAdministrador();
        UsuarioModel usuario = buscarParaEscritura(idusuario);
        validarNombre(datos.nombre());
        validarUsuario(datos.login());
        String login = datos.login().trim();
        if (usuarioRepository.existsByLoginAndIdusuarioNot(login, idusuario)) {
            throw new IllegalStateException("Ya existe otro usuario con el nombre de acceso indicado.");
        }

        Set<RolModel> actuales = usuario.getRoles();
        if (datos.idroles() == null && datos.idrol() != null && actuales.size() > 1
                && actuales.stream().noneMatch(rol -> datos.idrol().equals(rol.getIdrol()))) {
            throw new IllegalArgumentException("Usa idroles para editar una cuenta con varios roles.");
        }

        Set<RolModel> roles = actuales;
        if (datos.idroles() != null || (datos.idrol() != null && actuales.size() <= 1)) {
            roles = resolverRoles(datos.idrol(), datos.idroles());
        }
        boolean cambianRoles = !idsRoles(actuales).equals(idsRoles(roles));
        if (cambianRoles) {
            evaluarCambioDeRoles(usuario, roles);
            usuario.setRoles(roles);
        }

        boolean cambiaLogin = !login.equals(usuario.getLogin());
        usuario.setNombre(datos.nombre().trim());
        usuario.setLogin(login);
        UsuarioModel guardado = usuarioRepository.save(usuario);

        if (cambianRoles) {
            completarPerfiles(guardado, roles);
        }
        if (cambianRoles || cambiaLogin) {
            invalidarSesionesTrasCommit(idusuario);
        }
        return UsuarioRespuesta.desde(guardado);
    }

    @Transactional
    public UsuarioRespuesta restablecerClave(Integer idusuario, UsuarioClave datos) {
        if (datos == null) {
            throw new IllegalArgumentException("El cuerpo JSON no tiene el formato esperado.");
        }
        validarClave(datos.clave());
        UsuarioModel usuario = buscarParaEscritura(idusuario);
        if (claveService.verificar(datos.clave(), usuario.getClave())) {
            throw new IllegalStateException("La nueva contraseña debe ser distinta a la actual.");
        }

        usuario.setClave(claveService.generarHash(datos.clave()));
        recuperacionRepository.invalidar(idusuario);
        usuario = usuarioRepository.save(usuario);
        invalidarSesionesTrasCommit(idusuario);
        return UsuarioRespuesta.desde(usuario);
    }

    @Transactional
    public void eliminarUsuario(Integer idusuario) {
        rolRepository.bloquearRolAdministrador();
        UsuarioModel usuario = buscarParaEscritura(idusuario);

        if (meseroRepository.existsById(idusuario) || cocineroRepository.existsById(idusuario)) {
            throw new IllegalStateException(
                    "No se puede eliminar el usuario porque está registrado como mesero o cocinero.");
        }
        if (pedidoEstadoRepository.existsByUsuario_Idusuario(idusuario)) {
            throw new IllegalStateException(
                    "No se puede eliminar el usuario porque tiene registros en el historial de pedidos.");
        }

        protegerUltimoAdministrador(usuario);
        usuarioRepository.delete(usuario);
        invalidarSesionesTrasCommit(idusuario);
    }

    private UsuarioModel buscarParaEscritura(Integer idusuario) {
        return usuarioRepository.bloquearPorId(idusuario)
                .orElseThrow(() -> new NoSuchElementException("Usuario no encontrado."));
    }

    private void invalidarSesionesTrasCommit(Integer idusuario) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    invalidarSesiones(idusuario);
                }
            });
        } else {
            invalidarSesiones(idusuario);
        }
    }

    private void invalidarSesiones(Integer idusuario) {
        for (Object principal : registroSesiones.getAllPrincipals()) {
            if (principal instanceof UsuarioPrincipal usuarioPrincipal
                    && idusuario.equals(usuarioPrincipal.getIdusuario())) {
                for (SessionInformation informacion : registroSesiones.getAllSessions(principal, false)) {
                    informacion.expireNow();
                }
            }
        }
    }

    @Transactional
    public UsuarioModel nuevoUsuario(UsuarioModel datos) {
        Set<RolModel> roles = resolverRoles(null, List.copyOf(idsRoles(datos.getRoles())));
        return alta(datos.getNombre(), datos.getLogin(), datos.getClave(), roles);
    }

    private UsuarioModel alta(String nombre, String login, String clave, Set<RolModel> roles) {
        validarNombre(nombre);
        validarUsuario(login);
        validarClave(clave);
        if (usuarioRepository.existsByLogin(login.trim())) {
            throw new IllegalStateException("Ya existe un usuario con el nombre de acceso indicado.");
        }

        UsuarioModel usuario = new UsuarioModel();
        usuario.setNombre(nombre.trim());
        usuario.setLogin(login.trim());
        usuario.setClave(claveService.generarHash(clave));
        usuario.setRoles(roles);
        UsuarioModel guardado = usuarioRepository.save(usuario);
        completarPerfiles(guardado, roles);
        return guardado;
    }

    private void completarPerfiles(UsuarioModel usuario, Set<RolModel> roles) {
        Integer id = usuario.getIdusuario();
        if (tieneRol(roles, "Mesero") && !meseroRepository.existsById(id)) {
            MeseroModel mesero = new MeseroModel();
            mesero.setUsuario(usuario);
            meseroRepository.save(mesero);
        }
        if (tieneRol(roles, "Cocinero") && !cocineroRepository.existsById(id)) {
            CocineroModel cocinero = new CocineroModel();
            cocinero.setUsuario(usuario);
            cocineroRepository.save(cocinero);
        }
    }

    private void evaluarCambioDeRoles(UsuarioModel usuario, Set<RolModel> nuevos) {
        Integer idusuario = usuario.getIdusuario();
        if (idusuario.equals(idUsuarioAutenticado())) {
            throw new IllegalStateException("No puedes cambiar los roles de tu propia cuenta.");
        }
        if (meseroRepository.existsById(idusuario) && !tieneRol(nuevos, "Mesero")) {
            throw new IllegalStateException(
                    "El usuario está registrado como mesero; elimina ese registro antes de retirar el rol.");
        }
        if (cocineroRepository.existsById(idusuario) && !tieneRol(nuevos, "Cocinero")) {
            throw new IllegalStateException(
                    "El usuario está registrado como cocinero; elimina ese registro antes de retirar el rol.");
        }
        if (!tieneRol(nuevos, ROL_ADMINISTRADOR)) {
            protegerUltimoAdministrador(usuario);
        }
    }

    private void protegerUltimoAdministrador(UsuarioModel usuario) {
        Integer idusuario = usuario.getIdusuario();
        if (tieneRol(usuario.getRoles(), ROL_ADMINISTRADOR)
                && !usuarioRepository.existsByRoles_NombreIgnoreCaseAndIdusuarioNot(ROL_ADMINISTRADOR, idusuario)) {
            throw new IllegalStateException("El sistema debe conservar al menos un usuario con el rol ADMINISTRADOR.");
        }
    }

    private boolean tieneRol(Set<RolModel> roles, String nombre) {
        return roles.stream().anyMatch(rol -> nombre.equalsIgnoreCase(rol.getNombre()));
    }

    private Set<Integer> idsRoles(Set<RolModel> roles) {
        return roles.stream().map(RolModel::getIdrol).collect(Collectors.toSet());
    }

    private Integer idUsuarioAutenticado() {
        UsuarioPrincipal actual = UsuarioPrincipal.actual();
        return actual != null ? actual.getIdusuario() : null;
    }

    private void validarNombre(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre del usuario es obligatorio.");
        }

        if (nombre.trim().length() < 2 || nombre.trim().length() > 45) {
            throw new IllegalArgumentException("El nombre del usuario debe tener entre 2 y 45 caracteres.");
        }
    }

    private void validarUsuario(String nombreAcceso) {
        if (nombreAcceso == null || nombreAcceso.isBlank()) {
            throw new IllegalArgumentException("El nombre de acceso es obligatorio.");
        }

        if (!PATRON_USUARIO.matcher(nombreAcceso.trim()).matches()) {
            throw new IllegalArgumentException(
                    "El nombre de acceso debe tener entre 4 y 45 caracteres y solo letras, números, punto, guion bajo o guion.");
        }
    }

    private void validarClave(String clave) {
        if (clave == null || clave.isBlank()) {
            throw new IllegalArgumentException("La contraseña es obligatoria.");
        }

        if (clave.length() < CLAVE_MINIMA || clave.length() > CLAVE_MAXIMA) {
            throw new IllegalArgumentException("La contraseña debe tener entre 8 y 72 caracteres.");
        }
    }

    private Set<RolModel> resolverRoles(Integer idrol, List<Integer> idroles) {
        if (idrol != null && idroles != null) {
            throw new IllegalArgumentException("Envía idrol o idroles como asignación de roles.");
        }
        if (idrol == null && idroles == null) {
            throw new IllegalArgumentException("Indica los roles de la cuenta.");
        }
        List<Integer> ids = idroles != null ? idroles : List.of(idrol);
        Set<RolModel> roles = new LinkedHashSet<>();
        for (Integer id : new LinkedHashSet<>(ids)) {
            if (id == null) {
                throw new IllegalArgumentException("El identificador de rol es obligatorio.");
            }
            roles.add(rolRepository.findById(id)
                    .orElseThrow(() -> new IllegalArgumentException("El rol indicado no existe.")));
        }
        return roles;
    }
}
