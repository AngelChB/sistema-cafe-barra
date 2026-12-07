package pe.edu.restaurante.backend_restaurante.services;

import static org.junit.jupiter.api.Assertions.*;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import pe.edu.restaurante.backend_restaurante.models.*;
import pe.edu.restaurante.backend_restaurante.repositories.*;
import pe.edu.restaurante.backend_restaurante.security.UsuarioPrincipal;

class PedidoQrPermisosTest {
    @AfterEach
    void limpiarSesion() { SecurityContextHolder.clearContext(); }

    private void autenticar(String rol) {
        var autor = new UsuarioPrincipal(9, "Personal", "personal", "", List.of(rol), List.of());
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(autor, null, autor.getAuthorities()));
    }

    @SuppressWarnings("unchecked")
    private <T> T repo(Class<T> tipo, BiFunction<String, Object[], Object> llamada) {
        return (T) Proxy.newProxyInstance(tipo.getClassLoader(), new Class<?>[]{tipo},
            (obj, metodo, args) -> llamada.apply(metodo.getName(), args));
    }

    private void comprobarConfirmacion(String rol) {
        autenticar(rol);
        var pedido = new PedidoModel();
        pedido.setOrigenPedido("QR");
        var inicial = new EstadoPedidoModel(); inicial.setNombre("POR_CONFIRMAR");
        var pendiente = new EstadoPedidoModel(); pendiente.setNombre("PENDIENTE");
        pedido.setEstado(inicial);
        var usuario = new UsuarioModel(); usuario.setIdusuario(9);
        var mesero = new MeseroModel(); mesero.setUsuario(usuario);
        var historial = new AtomicReference<PedidoEstadoModel>();
        var servicio = new PedidoService();
        ReflectionTestUtils.setField(servicio, "mesaService", new MesaService());
        ReflectionTestUtils.setField(servicio, "pedidoRepository", repo(IPedidoRepository.class,
            (metodo, args) -> Optional.of(pedido)));
        ReflectionTestUtils.setField(servicio, "estadoPedidoRepository", repo(IEstadoPedidoRepository.class,
            (metodo, args) -> Optional.of(pendiente)));
        ReflectionTestUtils.setField(servicio, "meseroRepository", repo(IMeseroRepository.class,
            (metodo, args) -> {
                assertEquals("MESERO", rol, "El administrador no necesita perfil de mesero");
                return Optional.of(mesero);
            }));
        ReflectionTestUtils.setField(servicio, "usuarioRepository", repo(IUsuarioRepository.class,
            (metodo, args) -> usuario));
        ReflectionTestUtils.setField(servicio, "pedidoEstadoRepository", repo(IPedidoEstadoRepository.class,
            (metodo, args) -> { historial.set((PedidoEstadoModel) args[0]); return args[0]; }));
        assertSame(pedido, servicio.confirmarSolicitudQr(15));
        assertSame(pendiente, pedido.getEstado());
        assertSame(usuario, historial.get().getUsuario());
        if (rol.equals("MESERO")) assertSame(mesero, pedido.getMesero());
        else assertNull(pedido.getMesero());
    }

    @Test void administradorConfirmaSinPerfilMeseroYQuedaEnHistorial() { comprobarConfirmacion("ADMINISTRADOR"); }
    @Test void meseroConservaConfirmacionYAsignacion() { comprobarConfirmacion("MESERO"); }
    @Test void cocineroNoPuedeConfirmar() {
        autenticar("COCINERO");
        assertThrows(AccessDeniedException.class, () -> new PedidoService().confirmarSolicitudQr(15));
    }
    @Test void anonimoNoPuedeConfirmar() {
        SecurityContextHolder.clearContext();
        assertThrows(AccessDeniedException.class, () -> new PedidoService().confirmarSolicitudQr(15));
    }
}
