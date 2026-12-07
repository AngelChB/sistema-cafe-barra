package pe.edu.restaurante.backend_restaurante.services;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.security.access.AccessDeniedException;

import pe.edu.restaurante.backend_restaurante.dto.SolicitudPedidoQr;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

import pe.edu.restaurante.backend_restaurante.repositories.IClienteRepository;
import pe.edu.restaurante.backend_restaurante.repositories.ICocineroRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IComprobanteRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IEstadoPedidoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IMesaRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IMeseroRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IPagoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IPedidoEstadoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IPedidoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IProductoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IUsuarioRepository;
import pe.edu.restaurante.backend_restaurante.models.ClienteModel;
import pe.edu.restaurante.backend_restaurante.models.CocineroModel;
import pe.edu.restaurante.backend_restaurante.models.DetallePedidoModel;
import pe.edu.restaurante.backend_restaurante.models.EstadoPedidoModel;
import pe.edu.restaurante.backend_restaurante.models.MesaModel;
import pe.edu.restaurante.backend_restaurante.models.MeseroModel;
import pe.edu.restaurante.backend_restaurante.models.PedidoEstadoModel;
import pe.edu.restaurante.backend_restaurante.models.PedidoModel;
import pe.edu.restaurante.backend_restaurante.models.ProductoModel;
import pe.edu.restaurante.backend_restaurante.security.UsuarioPrincipal;

@Service
public class PedidoService {
    @Autowired private CuentaMesaService cuentas;

    private Optional<PedidoModel> buscarParaActualizar(Integer id) {
        return cuentas==null ? pedidoRepository.findByIdForUpdate(id) : Optional.of(cuentas.bloquearPedido(id));
    }

    @Autowired
    private IPedidoRepository pedidoRepository;

    @Autowired
    private IClienteRepository clienteRepository;

    @Autowired
    private IMesaRepository mesaRepository;

    @Autowired
    private MesaService mesaService;

    @Autowired
    private IEstadoPedidoRepository estadoPedidoRepository;

    @Autowired
    private ICocineroRepository cocineroRepository;

    @Autowired
    private IMeseroRepository meseroRepository;

    @Autowired
    private IProductoRepository productoRepository;

    @Autowired
    private IPedidoEstadoRepository pedidoEstadoRepository;

    @Autowired
    private IPagoRepository pagoRepository;

    @Autowired
    private IComprobanteRepository comprobanteRepository;

    @Autowired
    private IUsuarioRepository usuarioRepository;

    @Autowired
    private pe.edu.restaurante.backend_restaurante.repositories.IzipayIntentoRepository intentosIzipay;

    @Autowired private pe.edu.restaurante.backend_restaurante.repositories.CancelacionRepository cancelaciones;

    public ArrayList<PedidoModel> listarPedidos() {
        return new ArrayList<>(pedidoRepository.listarConfirmados());
    }

    public Optional<PedidoModel> listarPedidoPorId(Integer idpedido) {
        return pedidoRepository.findById(idpedido).filter(pedido -> !esEstado(pedido.getEstado(), "POR_CONFIRMAR"));
    }

    public List<PedidoModel> listarSolicitudesQr() {
        return pedidoRepository.listarSolicitudesQr();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PedidoModel registrarSolicitudQr(Integer numeroMesa, SolicitudPedidoQr datos) {
        if (datos == null) throw new IllegalArgumentException("El pedido es obligatorio.");
        if (datos.productos() == null || datos.productos().isEmpty() || datos.productos().size() > 100
                || (datos.notas() != null && datos.notas().length() > 255)) {
            throw new IllegalArgumentException("Revisa los productos y las notas del pedido.");
        }

        MesaModel mesa = mesaRepository.findByNumero(numeroMesa)
                .orElseThrow(() -> new NoSuchElementException("La mesa no existe."));
        ClienteModel clienteCuenta=null;
        if(cuentas!=null) {
            cuentas.bloquearMesa(mesa);
            var actual=cuentas.consultar(numeroMesa);
            if(datos.cuenta()!=null && !datos.cuenta().equals(actual.cuenta()))
                throw new IllegalStateException("La cuenta de la mesa cambió o ya se cerró. Revisa los datos antes de enviar.");
            cuentas.abiertos(mesa).stream().findFirst().ifPresent(cuentas::exigirSinPagoEnCurso);
            clienteCuenta=cuentas.clienteActivo(mesa).orElse(null);
        }
        if(clienteCuenta==null) {
            if(datos.nombre()==null || datos.nombre().isBlank() || datos.nombre().strip().length()>45
                    || datos.dni()==null || !datos.dni().matches("[0-9]{8}"))
                throw new IllegalArgumentException("Ingresa tu nombre y un DNI de 8 dígitos para abrir la cuenta de la mesa.");
            clienteRepository.registrarClienteQr(datos.nombre().strip(),datos.dni());
            clienteCuenta=clienteRepository.findByDni(datos.dni()).orElseThrow();
        }
        EstadoPedidoModel estado = estadoPedidoRepository.findByNombreIgnoreCase("POR_CONFIRMAR")
                .orElseThrow(() -> new IllegalStateException("El envío por QR todavía no está habilitado."));

        PedidoModel pedido = new PedidoModel();
        pedido.setCliente(clienteCuenta);
        pedido.setMesa(mesa);
        pedido.setOrigenPedido("QR");
        pedido.setEstado(estado);
        pedido.setFecha(LocalDateTime.now());

        var seleccionados = new HashSet<Integer>();
        var detalles = new ArrayList<DetallePedidoModel>();
        for (var linea : datos.productos()) {
            if (linea == null || linea.idproducto() == null || !seleccionados.add(linea.idproducto())
                    || linea.cantidad() == null || linea.cantidad() < 1 || linea.cantidad() > 99) {
                throw new IllegalArgumentException("Revisa las cantidades y productos seleccionados.");
            }
            ProductoModel producto = productoRepository.findById(linea.idproducto())
                    .orElseThrow(() -> new IllegalStateException("Un producto ya no está disponible."));
            if (!Boolean.TRUE.equals(producto.getDisponible())) {
                throw new IllegalStateException("Un producto ya no está disponible. Revisa la carta.");
            }
            var detalle = new DetallePedidoModel();
            detalle.setProducto(producto);
            detalle.setCantidad(linea.cantidad());
            detalle.setObservacion(datos.notas() == null || datos.notas().isBlank() ? null : datos.notas().strip());
            detalles.add(detalle);
        }
        agregarDetalles(pedido, detalles);
        PedidoModel guardado = pedidoRepository.save(pedido);
        if(cuentas!=null) {
            cuentas.asociar(guardado);
            mesaService.actualizarOcupacion(mesa);
        }
        registrarHistorial(guardado, estado, null);
        return guardado;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PedidoModel confirmarSolicitudQr(Integer idpedido) {
        UsuarioPrincipal autor = UsuarioPrincipal.actual();
        if (autor == null || (!autor.getRoles().contains("MESERO") && !autor.getRoles().contains("ADMINISTRADOR"))) {
            throw new AccessDeniedException("Solo un mesero o administrador puede confirmar solicitudes QR.");
        }
        PedidoModel pedido = buscarParaActualizar(idpedido)
                .orElseThrow(() -> new NoSuchElementException("Pedido no encontrado."));
        if (!"QR".equals(pedido.getOrigenPedido()) || !esEstado(pedido.getEstado(), "POR_CONFIRMAR")) {
            throw new IllegalStateException("La solicitud ya no está por confirmar.");
        }
        if (cancelaciones != null && cancelaciones.pendiente(idpedido))
            throw new IllegalStateException("La solicitud tiene una cancelación pendiente.");
        for (var detalle : pedido.getDetalles()) {
            if (!Boolean.TRUE.equals(detalle.getProducto().getDisponible())) {
                throw new IllegalStateException("La solicitud tiene un producto que ya no está disponible.");
            }
        }
        mesaService.bloquearMesas(pedido.getMesa());
        if (autor.getRoles().contains("MESERO")) {
            pedido.setMesero(meseroRepository.findById(autor.getIdusuario())
                    .orElseThrow(() -> new IllegalStateException("Falta el perfil de mesero para tu cuenta.")));
        }
        EstadoPedidoModel pendiente = estadoPedidoRepository.findByNombreIgnoreCase("PENDIENTE")
                .orElseThrow(() -> new IllegalStateException("Falta el estado Pendiente."));
        pedido.setEstado(pendiente);
        registrarHistorial(pedido, pendiente);
        mesaService.actualizarOcupacion(pedido.getMesa());
        return pedido;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PedidoModel nuevoPedido(PedidoModel datos) {
        return nuevoPedido(datos, false);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PedidoModel nuevoPedido(PedidoModel datos, boolean soloPendiente) {
        EstadoPedidoModel estado = obtenerEstado(datos.getEstado());

        if (estado == null) {
            throw new IllegalArgumentException("El estado del pedido es obligatorio.");
        }

        if (esEstado(estado, "POR_CONFIRMAR")) {
            throw new IllegalArgumentException("Las solicitudes QR se crean desde la carta.");
        }

        if (esEstado(estado, "EN_CAMINO") || esEstado(estado, "ENTREGADO") || esEstado(estado, "CANCELADO") || esEstado(estado, "PAGADO")) {
            throw new IllegalArgumentException("El envío y la entrega se registran desde sus acciones específicas.");
        }

        if (soloPendiente && !esEstado(estado, "PENDIENTE")) {
            throw new IllegalArgumentException("Los nuevos pedidos deben comenzar en estado PENDIENTE.");
        }

        if (datos.getDetalles() == null || datos.getDetalles().isEmpty()) {
            throw new IllegalArgumentException("El pedido debe registrar al menos un detalle.");
        }

        PedidoModel pedido = new PedidoModel();
        pedido.setCliente(obtenerCliente(datos.getCliente()));
        pedido.setMesa(obtenerMesa(datos.getMesa()));
        mesaService.bloquearMesas(pedido.getMesa());
        if(cuentas!=null) cuentas.abiertos(pedido.getMesa()).stream().findFirst().ifPresent(cuentas::exigirSinPagoEnCurso);
        pedido.setEstado(estado);
        UsuarioPrincipal autor = UsuarioPrincipal.actual();
        if (!soloPendiente) {
            pedido.setCocinero(obtenerCocinero(datos.getCocinero()));
        }
        if (autor != null && autor.getRoles().contains("MESERO")) {
            pedido.setMesero(meseroRepository.findById(autor.getIdusuario())
                    .orElseThrow(() -> new IllegalStateException("Falta el perfil de mesero para tu cuenta.")));
        } else if (!soloPendiente) {
            pedido.setMesero(obtenerMesero(datos.getMesero()));
        }
        pedido.setOrigenPedido(validarOrigen(datos.getOrigenPedido()));
        pedido.setFecha(datos.getFecha() != null ? datos.getFecha() : LocalDateTime.now());

        agregarDetalles(pedido, datos.getDetalles());

        PedidoModel pedidoGuardado = pedidoRepository.save(pedido);
        if(cuentas!=null) cuentas.asociar(pedidoGuardado);
        registrarHistorial(pedidoGuardado, estado);
        mesaService.actualizarOcupacion(pedidoGuardado.getMesa());

        return pedidoGuardado;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PedidoModel actualizarPedido(Integer idpedido, PedidoModel datos) {
        PedidoModel pedido = buscarParaActualizar(idpedido)
                .orElseThrow(() -> new NoSuchElementException("Pedido no encontrado."));

        validarPedidoModificable(pedido);

        if (esEstado(pedido.getEstado(), "POR_CONFIRMAR")) {
            throw new IllegalStateException("La solicitud QR se debe confirmar desde Pedidos.");
        }

        EstadoPedidoModel nuevoEstado = null;

        if (datos.getEstado() != null) {
            nuevoEstado = obtenerEstado(datos.getEstado());

            if (nuevoEstado == null) {
                throw new IllegalArgumentException("El estado indicado no existe.");
            }

            if (esEstado(nuevoEstado, "POR_CONFIRMAR")) {
                throw new IllegalArgumentException("Este estado se reserva para las solicitudes QR.");
            }

            if (esEstado(nuevoEstado, "EN_CAMINO") || esEstado(nuevoEstado, "ENTREGADO")) {
                throw new IllegalStateException("Usa las acciones de envío de Cocina o confirmación de entrega del mesero.");
            }

            if (esEstado(nuevoEstado, "PAGADO")) throw new IllegalStateException("El pago se registra desde Cobranza.");
            if (esEstado(nuevoEstado, "CANCELADO")) {
                throw new IllegalStateException(
                        "Para cancelar un pedido use PUT /pedidos/{idpedido}/cancelar.");
            }
        }

        if(pedido.getCuentaMesa()!=null && ((datos.getMesa()!=null && !java.util.Objects.equals(datos.getMesa().getIdmesa(),pedido.getMesa().getIdmesa()))
                || (datos.getCliente()!=null && !java.util.Objects.equals(datos.getCliente().getIdcliente(),pedido.getCliente()==null?null:pedido.getCliente().getIdcliente()))))
            throw new IllegalStateException("La mesa y el cliente pertenecen a una cuenta abierta y no se pueden cambiar por pedido.");
        MesaModel mesaAnterior = pedido.getMesa();
        mesaService.bloquearMesas(mesaAnterior, datos.getMesa());

        if (datos.getCliente() != null) {
            pedido.setCliente(obtenerCliente(datos.getCliente()));
        }

        if (datos.getMesa() != null) {
            pedido.setMesa(obtenerMesa(datos.getMesa()));
        }

        if (datos.getCocinero() != null) {
            pedido.setCocinero(obtenerCocinero(datos.getCocinero()));
        }

        if (datos.getMesero() != null) {
            pedido.setMesero(obtenerMesero(datos.getMesero()));
        }

        if (datos.getFecha() != null) {
            pedido.setFecha(datos.getFecha());
        }

        if (datos.getOrigenPedido() != null && !datos.getOrigenPedido().isBlank()) {
            pedido.setOrigenPedido(validarOrigen(datos.getOrigenPedido()));
        }

        boolean cambioEstado = false;

        if (nuevoEstado != null
                && (pedido.getEstado() == null
                || !pedido.getEstado().getIdestado().equals(nuevoEstado.getIdestado()))) {
            pedido.setEstado(nuevoEstado);
            cambioEstado = true;
        }

        if (datos.getDetalles() != null && !datos.getDetalles().isEmpty()) {
            pedido.getDetalles().clear();
            agregarDetalles(pedido, datos.getDetalles());
        }

        PedidoModel pedidoGuardado = pedidoRepository.save(pedido);

        if (cambioEstado) {
            registrarHistorial(pedidoGuardado, nuevoEstado);
        }
        mesaService.actualizarOcupacion(mesaAnterior, pedidoGuardado.getMesa());

        return pedidoGuardado;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PedidoModel actualizarEstadoCocina(Integer idpedido, Integer idestado) {
        if (idestado == null) {
            throw new IllegalArgumentException("El estado del pedido es obligatorio.");
        }
        PedidoModel pedido = buscarParaActualizar(idpedido)
                .orElseThrow(() -> new NoSuchElementException("Pedido no encontrado."));
        validarPedidoModificable(pedido);
        EstadoPedidoModel actual = pedido.getEstado();
        EstadoPedidoModel destino = estadoPedidoRepository.findById(idestado)
                .orElseThrow(() -> new IllegalArgumentException("El estado indicado no existe."));

        boolean transicionPermitida = (esEstado(actual, "PENDIENTE") && esEstado(destino, "EN_PREPARACION"))
                || (esEstado(actual, "EN_PREPARACION") && esEstado(destino, "LISTO"))
                || (esEstado(actual, "LISTO") && esEstado(destino, "EN_CAMINO"));
        if (!transicionPermitida) {
            throw new IllegalStateException("La comanda ya no admite el cambio de estado solicitado.");
        }
        mesaService.bloquearMesas(pedido.getMesa());
        UsuarioPrincipal autor = UsuarioPrincipal.actual();
        if (esEstado(actual, "PENDIENTE") && pedido.getCocinero() == null
                && autor != null && autor.getRoles().contains("COCINERO")) {
            pedido.setCocinero(cocineroRepository.findById(autor.getIdusuario())
                    .orElseThrow(() -> new IllegalStateException("Falta el perfil de cocinero para tu cuenta.")));
        }
        pedido.setEstado(destino);
        PedidoModel guardado = pedidoRepository.save(pedido);
        registrarHistorial(guardado, destino);
        mesaService.actualizarOcupacion(guardado.getMesa());
        return guardado;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PedidoModel confirmarEntrega(Integer idpedido) {
        UsuarioPrincipal autor = UsuarioPrincipal.actual();
        if (autor == null || (!autor.getRoles().contains("MESERO")
                && !autor.getRoles().contains("ADMINISTRADOR"))) {
            throw new AccessDeniedException("Solo un mesero o administrador puede confirmar la entrega.");
        }
        PedidoModel pedido = buscarParaActualizar(idpedido)
                .orElseThrow(() -> new NoSuchElementException("Pedido no encontrado."));
        validarPedidoModificable(pedido);
        if (!esEstado(pedido.getEstado(), "EN_CAMINO")) {
            throw new IllegalStateException("Solo se puede confirmar la entrega de un pedido en camino a la mesa.");
        }
        EstadoPedidoModel entregado = estadoPedidoRepository.findByNombreIgnoreCase("ENTREGADO")
                .orElseThrow(() -> new IllegalStateException("Falta el estado ENTREGADO."));
        mesaService.bloquearMesas(pedido.getMesa());
        pedido.setEstado(entregado);
        PedidoModel guardado = pedidoRepository.save(pedido);
        registrarHistorial(guardado, entregado);
        mesaService.actualizarOcupacion(guardado.getMesa());
        return guardado;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void eliminarPedido(Integer idpedido) {
        PedidoModel pedido = buscarParaActualizar(idpedido)
                .orElseThrow(() -> new NoSuchElementException("Pedido no encontrado."));

        if (pedido.getEstado() != null && "PAGADO".equalsIgnoreCase(pedido.getEstado().getNombre())) {
            throw new IllegalStateException("No se puede eliminar un pedido pagado.");
        }

        if (pagoRepository.existsByPedido_Idpedido(idpedido)
                || comprobanteRepository.existsByPedido_Idpedido(idpedido)
                || pedidoEstadoRepository.existsByPedido_Idpedido(idpedido)) {
            throw new IllegalStateException(
                    "No se puede eliminar el pedido porque tiene pagos, comprobantes o historial. Use la cancelación.");
        }

        mesaService.bloquearMesas(pedido.getMesa());
        pedidoRepository.delete(pedido);
        mesaService.actualizarOcupacion(pedido.getMesa());
    }

    private void agregarDetalles(PedidoModel pedido, Iterable<DetallePedidoModel> detalles) {
        for (DetallePedidoModel datosDetalle : detalles) {
            if (datosDetalle == null) {
                throw new IllegalArgumentException("Los detalles del pedido no pueden contener valores nulos.");
            }

            ProductoModel producto = obtenerProducto(datosDetalle.getProducto());

            if (producto == null) {
                throw new IllegalArgumentException("Cada detalle debe indicar un producto.");
            }

            if (datosDetalle.getCantidad() == null || datosDetalle.getCantidad() <= 0) {
                throw new IllegalArgumentException("La cantidad de cada producto debe ser mayor que cero.");
            }

            BigDecimal precio = producto.getPrecio();

            if (precio == null || precio.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("El precio unitario no puede ser negativo.");
            }

            DetallePedidoModel detalle = new DetallePedidoModel();
            detalle.setProducto(producto);
            detalle.setPedido(pedido);
            detalle.setCantidad(datosDetalle.getCantidad());
            detalle.setPrecioUnitario(precio);
            detalle.setObservacion(datosDetalle.getObservacion());

            pedido.getDetalles().add(detalle);
        }
    }

    private ClienteModel obtenerCliente(ClienteModel datos) {
        if (datos == null) {
            return null;
        }

        if (datos.getIdcliente() == null) {
            throw new IllegalArgumentException("El cliente indicado no es válido.");
        }

        return clienteRepository.findById(datos.getIdcliente())
                .orElseThrow(() -> new IllegalArgumentException("El cliente indicado no existe."));
    }

    private MesaModel obtenerMesa(MesaModel datos) {
        if (datos == null) {
            return null;
        }

        if (datos.getIdmesa() == null) {
            throw new IllegalArgumentException("La mesa indicada no es válida.");
        }

        return mesaRepository.findById(datos.getIdmesa())
                .orElseThrow(() -> new IllegalArgumentException("La mesa indicada no existe."));
    }

    private EstadoPedidoModel obtenerEstado(EstadoPedidoModel datos) {
        if (datos == null || datos.getIdestado() == null) {
            return null;
        }

        return estadoPedidoRepository.findById(datos.getIdestado())
                .orElseThrow(() -> new IllegalArgumentException("El estado indicado no existe."));
    }

    private CocineroModel obtenerCocinero(CocineroModel datos) {
        if (datos == null) {
            return null;
        }

        if (datos.getIdcocinero() == null) {
            throw new IllegalArgumentException("El cocinero indicado no es válido.");
        }

        return cocineroRepository.findById(datos.getIdcocinero())
                .orElseThrow(() -> new IllegalArgumentException("El cocinero indicado no existe."));
    }

    private MeseroModel obtenerMesero(MeseroModel datos) {
        if (datos == null) {
            return null;
        }

        if (datos.getIdmesero() == null) {
            throw new IllegalArgumentException("El mesero indicado no es válido.");
        }

        return meseroRepository.findById(datos.getIdmesero())
                .orElseThrow(() -> new IllegalArgumentException("El mesero indicado no existe."));
    }

    private ProductoModel obtenerProducto(ProductoModel datos) {
        if (datos == null || datos.getIdproducto() == null) {
            return null;
        }

        return productoRepository.findById(datos.getIdproducto())
                .orElseThrow(() -> new IllegalArgumentException("El producto indicado no existe."));
    }

    private String validarOrigen(String origen) {
        if (origen == null || origen.isBlank()) {
            throw new IllegalArgumentException("El origen del pedido es obligatorio.");
        }

        String normalizado = origen.trim().toUpperCase();

        if (!normalizado.equals("QR") && !normalizado.equals("MESERO")) {
            throw new IllegalArgumentException("El origen del pedido debe ser QR o MESERO.");
        }

        return normalizado;
    }

    private void validarPedidoModificable(PedidoModel pedido) {
        if(cuentas!=null) cuentas.exigirSinPagoEnCurso(pedido);
        if (cancelaciones != null && cancelaciones.pendiente(pedido.getIdpedido()))
            throw new IllegalStateException("Cancelación solicitada: detén la preparación y consulta con el administrador.");
        if (intentosIzipay != null && intentosIzipay.hayPagoActivo(pedido.getIdpedido())) {
            throw new IllegalStateException("No se puede cambiar un pedido con un pago Izipay en proceso.");
        }
        if (esEstado(pedido.getEstado(), "CANCELADO")) {
            throw new IllegalStateException("No se puede modificar un pedido cancelado.");
        }

        if (esEstado(pedido.getEstado(), "PAGADO")) {
            throw new IllegalStateException("No se puede modificar un pedido pagado.");
        }

        if (pagoRepository.existsByPedido_Idpedido(pedido.getIdpedido())
                || comprobanteRepository.existsByPedido_Idpedido(pedido.getIdpedido())) {
            throw new IllegalStateException(
                    "No se puede modificar el pedido porque tiene pagos o comprobantes registrados.");
        }
    }

    private boolean esEstado(EstadoPedidoModel estado, String nombre) {
        return estado != null
                && estado.getNombre() != null
                && nombre.equalsIgnoreCase(estado.getNombre().trim());
    }

    private void registrarHistorial(PedidoModel pedido, EstadoPedidoModel estado) {
        registrarHistorial(pedido, estado, UsuarioPrincipal.actual());
    }

    private void registrarHistorial(PedidoModel pedido, EstadoPedidoModel estado, UsuarioPrincipal autor) {
        PedidoEstadoModel historial = new PedidoEstadoModel();
        historial.setFecha(LocalDateTime.now());
        historial.setPedido(pedido);
        historial.setEstado(estado);

        if (autor != null) {
            historial.setUsuario(usuarioRepository.getReferenceById(autor.getIdusuario()));
            historial.setMesero(pedido.getMesero());
        }

        pedidoEstadoRepository.save(historial);
    }

}

