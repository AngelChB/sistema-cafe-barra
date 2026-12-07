package pe.edu.restaurante.backend_restaurante;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;


import pe.edu.restaurante.backend_restaurante.repositories.IOpcionRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IPagoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IPedidoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IUsuarioRepository;

import pe.edu.restaurante.backend_restaurante.repositories.IEstadoPedidoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IMesaRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IProductoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IRolRepository;
import pe.edu.restaurante.backend_restaurante.dto.RegistroPagoCobranza;
import pe.edu.restaurante.backend_restaurante.dto.UsuarioNuevo;
import pe.edu.restaurante.backend_restaurante.dto.UsuarioRespuesta;
import pe.edu.restaurante.backend_restaurante.models.DetallePedidoModel;
import pe.edu.restaurante.backend_restaurante.models.EstadoPedidoModel;
import pe.edu.restaurante.backend_restaurante.models.PedidoModel;
import pe.edu.restaurante.backend_restaurante.models.RolModel;
import pe.edu.restaurante.backend_restaurante.security.UsuarioPrincipal;
import pe.edu.restaurante.backend_restaurante.services.PagoService;
import pe.edu.restaurante.backend_restaurante.services.PedidoEstadoService;
import pe.edu.restaurante.backend_restaurante.services.PedidoService;
import pe.edu.restaurante.backend_restaurante.services.UsuarioService;

@SpringBootTest(properties={
    "spring.datasource.url=jdbc:h2:mem:restaurante_contexto;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa", "spring.datasource.password=", "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect", "spring.jpa.hibernate.ddl-auto=create-drop",
    "RESTAURANTE_IZIPAY_ENABLED=false", "logging.level.root=WARN", "RESTAURANTE_FOTOS_PRODUCTOS=${java.io.tmpdir}/restaurante-fotos-pruebas"
})
class BackendRestauranteApplicationTests {

    @Autowired
    private IOpcionRepository opciones;

    @Autowired
    private IUsuarioRepository usuarios;

    @Autowired
    private IPedidoRepository pedidos;

    @Autowired
    private IPagoRepository pagos;

    @Test
    @Transactional(readOnly = true)
    void consultaOpcionesSinModificarElEsquema() {
        assertTrue(opciones.buscarPorUsuario(-1).isEmpty());
        usuarios.existsByRoles_NombreIgnoreCaseAndIdusuarioNot("Administrador", -1);
    }

    @Test
    @Transactional(readOnly = true)
    void consultaCobranzaConElEsquemaExistente() {
        pedidos.listarPendientesDeCobranza();
        pagos.listarAprobadosParaCobranza();
        assertTrue(pedidos.buscarPendienteDeCobranza(-1).isEmpty());
    }

    @Autowired
    private UsuarioService usuarioService;
    @Autowired
    private PedidoService pedidoService;
    @Autowired
    private PedidoEstadoService historialService;
    @Autowired
    private PagoService pagoService;
    @Autowired
    private IRolRepository roles;
    @Autowired
    private IEstadoPedidoRepository estados;
    @Autowired
    private IMesaRepository mesas;
    @Autowired
    private IProductoRepository productos;
    @Autowired
    private EntityManager entidad;

    @Test
    @Transactional
    void guardaResponsablesYAutorDeCadaCambio() {
        prepararCatalogo();
        var mesero = crearPersonal("Mesero");
        var cocinero = crearPersonal("Cocinero");
        var segundoCocinero = crearPersonal("Cocinero");
        var cajero = crearPersonal("Cajero");

        var producto = productos.findAll().stream().filter(p -> p.getPrecio().signum() > 0)
                .findFirst().orElseThrow();
        var detalle = new DetallePedidoModel();
        detalle.setProducto(producto);
        detalle.setCantidad(1);
        var datos = new PedidoModel();
        datos.setMesa(mesas.findAll().stream().findFirst().orElseThrow());
        datos.setEstado(estado("PENDIENTE"));
        datos.setOrigenPedido("MESERO");
        datos.setDetalles(List.of(detalle));

        try {
            iniciarSesionDePrueba(mesero, "MESERO");
            var pedido = pedidoService.nuevoPedido(datos, true);
            var id = pedido.getIdpedido();
            iniciarSesionDePrueba(cocinero, "COCINERO");
            pedidoService.actualizarEstadoCocina(id, estado("EN_PREPARACION").getIdestado());
            iniciarSesionDePrueba(segundoCocinero, "COCINERO");
            pedidoService.actualizarEstadoCocina(id, estado("LISTO").getIdestado());
            pedidoService.actualizarEstadoCocina(id, estado("EN_CAMINO").getIdestado());
            iniciarSesionDePrueba(mesero, "MESERO");
            pedidoService.confirmarEntrega(id);
            iniciarSesionDePrueba(cajero, "CAJERO");
            cajaService.abrir(new pe.edu.restaurante.backend_restaurante.dto.CajaDatos.Apertura("Pruebas", java.math.BigDecimal.ZERO));
            pagoService.registrarCobro(id,
                    new RegistroPagoCobranza(RegistroPagoCobranza.Metodo.TARJETA, producto.getPrecio(), null));
            entidad.flush();
            entidad.clear();

            var guardado = pedidoService.listarPedidoPorId(id).orElseThrow();
            assertEquals(mesero.idusuario(), guardado.getMesero().getIdmesero());
            assertEquals(cocinero.idusuario(), guardado.getCocinero().getIdcocinero());
            var historial = historialService.listarHistorialPorPedido(id);
            assertEquals(List.of("PENDIENTE", "EN_PREPARACION", "LISTO", "EN_CAMINO", "ENTREGADO", "PAGADO"),
                    historial.stream().map(movimiento -> movimiento.getEstado().getNombre()).toList());
            assertEquals(List.of(mesero.idusuario(), cocinero.idusuario(), segundoCocinero.idusuario(),
                    segundoCocinero.idusuario(), mesero.idusuario(), cajero.idusuario()),
                    historial.stream().map(movimiento -> movimiento.getUsuario().getIdusuario()).toList());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Autowired private pe.edu.restaurante.backend_restaurante.services.CajaService cajaService;
    @Autowired private pe.edu.restaurante.backend_restaurante.repositories.ICategoriaRepository categorias;
    private void prepararCatalogo() {
        for(String nombre:List.of("PENDIENTE","EN_PREPARACION","LISTO","EN_CAMINO","ENTREGADO","PAGADO","CANCELADO","POR_CONFIRMAR")) {
            if(estados.findByNombreIgnoreCase(nombre).isEmpty()) {var e=new EstadoPedidoModel();e.setNombre(nombre);estados.save(e);}
        }
        var categoria=new pe.edu.restaurante.backend_restaurante.models.CategoriaModel();categoria.setNombre("Pruebas");categorias.save(categoria);
        var producto=new pe.edu.restaurante.backend_restaurante.models.ProductoModel();producto.setNombre("Café");producto.setPrecio(new java.math.BigDecimal("12.00"));producto.setDisponible(true);producto.setCategoria(categoria);productos.save(producto);
        var mesa=new pe.edu.restaurante.backend_restaurante.models.MesaModel();mesa.setNumero(100);mesa.setEstado("LIBRE");mesas.save(mesa);
    }

    private UsuarioRespuesta crearPersonal(String nombreRol) {
        var rol = roles.findByNombreIgnoreCase(nombreRol).orElseGet(() -> {
            var nuevo = new RolModel();
            nuevo.setNombre(nombreRol);
            return roles.save(nuevo);
        });
        var login = "prueba." + UUID.randomUUID();
        return usuarioService.registrarUsuario(new UsuarioNuevo("Personal de prueba", login,
                "Clave-de-prueba-2026", null, List.of(rol.getIdrol())));
    }

    private EstadoPedidoModel estado(String nombre) {
        return estados.findByNombreIgnoreCase(nombre).orElseThrow();
    }

    private void iniciarSesionDePrueba(UsuarioRespuesta usuario, String rol) {
        var principal = new UsuarioPrincipal(usuario.idusuario(), usuario.nombre(), usuario.login(),
                null, List.of(rol), List.of());
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities()));
    }
    @Autowired
    private pe.edu.restaurante.backend_restaurante.services.ProductoService productoService;
    @Autowired
    private pe.edu.restaurante.backend_restaurante.services.FotoProductoService fotoProductoService;

    @Test
    @Transactional
    void guardaFotoYRecuperaElArchivoDesdeLaRutaPersistida() throws Exception {
        prepararCatalogo();
        var bytes = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(2, 2,
                java.awt.image.BufferedImage.TYPE_INT_RGB), "png", bytes);
        var foto = new org.springframework.mock.web.MockMultipartFile("foto", "prueba.png", "image/png",
                bytes.toByteArray());
        var datos = new pe.edu.restaurante.backend_restaurante.models.ProductoModel();
        datos.setNombre("Foto de prueba");
        datos.setCategoria(productos.findAll().getFirst().getCategoria());
        datos.setPrecio(java.math.BigDecimal.TEN);
        datos.setDisponible(true);
        var guardado = productoService.nuevoProducto(datos, foto);
        entidad.flush();
        entidad.clear();

        String ruta = productoService.listarProductoPorId(guardado.getIdproducto()).orElseThrow().getUrlimg();
        assertTrue(ruta.startsWith("/productos/fotos/"));
        var respuesta = fotoProductoService.consultar(ruta.substring("/productos/fotos/".length()));
        assertEquals(200, respuesta.getStatusCode().value());
        assertEquals("image/png", respuesta.getHeaders().getContentType().toString());
        try (var archivo = respuesta.getBody().getInputStream()) {
            assertEquals(2, javax.imageio.ImageIO.read(archivo).getWidth());
        }
    }

}
