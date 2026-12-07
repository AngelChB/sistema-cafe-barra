package pe.edu.restaurante.backend_restaurante.services;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.security.access.AccessDeniedException;
import pe.edu.restaurante.backend_restaurante.config.IzipayConfig;
import pe.edu.restaurante.backend_restaurante.dto.IzipayDatos.*;
import pe.edu.restaurante.backend_restaurante.dto.RegistroPagoCobranza;
import pe.edu.restaurante.backend_restaurante.models.PedidoModel;
import pe.edu.restaurante.backend_restaurante.repositories.IzipayIntentoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IzipayIntentoRepository.Intento;
import pe.edu.restaurante.backend_restaurante.repositories.IPedidoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IPagoRepository;
import pe.edu.restaurante.backend_restaurante.security.UsuarioPrincipal;
import tools.jackson.databind.JsonNode;

@Service
public class IzipayService {
    @org.springframework.beans.factory.annotation.Autowired private CuentaMesaService cuentas;
    @org.springframework.beans.factory.annotation.Autowired private pe.edu.restaurante.backend_restaurante.repositories.CancelacionRepository cancelaciones;
    @org.springframework.beans.factory.annotation.Autowired
    private CajaService caja;
    private final IzipayConfig config;
    private final IzipayIntentoRepository intentos;
    private final IPedidoRepository pedidos;
    private final IPagoRepository pagos;
    private final PagoService pagoService;
    private final IzipayCliente cliente;
    private final IzipayFirma firma;
    private final TransactionTemplate tx;

    public IzipayService(IzipayConfig config, IzipayIntentoRepository intentos, IPedidoRepository pedidos,
            IPagoRepository pagos, PagoService pagoService, IzipayCliente cliente, IzipayFirma firma,
            PlatformTransactionManager gestor) {
        this.config=config; this.intentos=intentos; this.pedidos=pedidos; this.pagos=pagos;
        this.pagoService=pagoService; this.cliente=cliente; this.firma=firma;
        tx=new TransactionTemplate(gestor); tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    public Estado estado(int pedido) {
        return tx.execute(s -> resumen(obtener(pedido, false)));
    }

    public Sesion iniciar(int idpedido, Inicio datos) {
        config.comprobar();
        Intento intento=tx.execute(s -> {
            if(caja!=null)caja.exigirAbierta();
            PedidoModel pedido=obtener(idpedido, true);
            if(cuentas!=null) { cuentas.exigirCobrable(pedido); cuentas.exigirSinPagoEnCurso(pedido); }
            if (cancelaciones != null && cancelaciones.pendiente(idpedido)) throw new IllegalStateException("El pedido tiene una cancelación pendiente de autorización.");
            if (!"ENTREGADO".equals(pedido.getEstado().getNombre()))
                throw new IllegalStateException("El mesero debe confirmar la entrega antes del pago.");
            if (pagos.existsByPedido_Idpedido(idpedido)) throw new IllegalStateException("El pedido ya tiene un pago registrado.");
            if (intentos.activo(idpedido).isPresent())
                throw new IllegalStateException("Ya hay un pago con Izipay en proceso. Revisa su estado antes de iniciar otro cobro.");
            BigDecimal monto=total(pedido);
            if (datos == null || datos.totalEsperado() == null || monto.compareTo(datos.totalEsperado()) != 0)
                throw new IllegalStateException("El total cambió. Actualiza el pedido antes de pagar.");
            BigDecimal efectivo=datos.efectivo()==null ? BigDecimal.ZERO : datos.efectivo();
            BigDecimal recibido=datos.recibido()==null ? BigDecimal.ZERO : datos.recibido();
            if (efectivo.signum()<0 || efectivo.stripTrailingZeros().scale()>2 || efectivo.compareTo(monto)>=0)
                throw new IllegalArgumentException("La parte en efectivo debe ser menor al total y tener hasta dos decimales.");
            if (efectivo.signum()>0) {
                if (UsuarioPrincipal.actual()==null) throw new AccessDeniedException("El pago mixto se inicia únicamente desde Caja.");
                if (!Boolean.TRUE.equals(datos.efectivoConfirmado()) || recibido.compareTo(efectivo)<0 || recibido.stripTrailingZeros().scale()>2
                        || recibido.compareTo(new BigDecimal("99999999.99"))>0)
                    throw new IllegalArgumentException("Confirma el efectivo recibido, que debe cubrir la parte en efectivo.");
            } else if (recibido.signum()!=0 || Boolean.TRUE.equals(datos.efectivoConfirmado())) throw new IllegalArgumentException("El cobro en línea no incluye efectivo.");
            String id=UUID.randomUUID().toString().replace("-", "");
            UsuarioPrincipal autor=UsuarioPrincipal.actual();
            var nuevo=new Intento(id,idpedido,id, "T"+id.substring(0,14).toUpperCase(),monto.subtract(efectivo),"CREANDO",
                    config.comercio,config.sandbox,autor == null ? null : autor.getIdusuario(),null,null,LocalDateTime.now(),efectivo,recibido);
            intentos.insertar(nuevo);
            if(caja!=null)caja.reservarIntento(nuevo.id());
            return nuevo;
        });
        String token;
        try {
            token=cliente.token(intento);
            if (token == null || token.isBlank()) throw new IllegalStateException("Izipay no entregó una sesión de pago.");
        } catch (RuntimeException ex) {
            tx.executeWithoutResult(s -> { obtener(idpedido, true); intentos.errorInicio(intento.id()); });
            throw ex;
        }
        tx.executeWithoutResult(s -> { obtener(idpedido,true); intentos.preparado(intento.id()); });
        var configuracion=new HashMap<String,Object>();
        configuracion.put("transactionId",intento.transaccion()); configuracion.put("action","pay");
        configuracion.put("merchantCode",intento.comercio());
        configuracion.put("order",Map.of("orderNumber",intento.orden(),"currency","PEN","amount",intento.monto().toPlainString(),
                "processType","AT","merchantBuyerId","RESTAURANTE_"+idpedido,
                "dateTimeTransaction",Long.toString(System.currentTimeMillis())+"000"));
        configuracion.put("render",Map.of("typeForm","pop-up"));
        if (config.demo && config.sandbox) {
            configuracion.put("billing",Map.ofEntries(Map.entry("firstName","Lucho"),Map.entry("lastName","Torres"),
                    Map.entry("email","luchotorres@izipay.pe"),Map.entry("phoneNumber","989897960"),
                    Map.entry("street","Av. Jorge Chávez 275"),Map.entry("city","Lima"),Map.entry("state","Lima"),
                    Map.entry("country","PE"),Map.entry("postalCode","15000"),Map.entry("documentType","DNI"),
                    Map.entry("document","12345678")));
        }
        if (!config.ipn.isBlank()) configuracion.put("urlIPN",config.ipn);
        return new Sesion(intento.id(),token,config.rsa,config.sdk(),configuracion);
    }

    public Estado confirmar(Integer pedidoEsperado, Resultado resultado) {
        config.comprobar();
        if (config.demo) {
            if (pedidoEsperado == null) throw new AccessDeniedException("La demo no admite notificaciones IPN.");
            return verificar(pedidoEsperado);
        }
        JsonNode firmado=firma.validar(resultado);
        Intento intento=intentos.porTransaccion(firmado.path("transactionId").asString(""))
                .orElseThrow(() -> new NoSuchElementException("Intento de pago no encontrado."));
        if (pedidoEsperado != null && pedidoEsperado != intento.idpedido()) throw new AccessDeniedException("Pago ajeno al pedido.");
        return aplicar(intento,firmado,false);
    }

    public Estado verificar(int idpedido) {
        config.comprobar();
        Intento intento=(cuentas==null ? intentos.activo(idpedido) : tx.execute(s -> cuentas.intentoActivo(obtener(idpedido,false)))).orElse(null);
        if (intento == null) return estado(idpedido);
        JsonNode respuesta=cliente.consultar(intento);
        return aplicar(intento,respuesta,true);
    }

    private Estado aplicar(Intento recibido, JsonNode datos, boolean consulta) {
        return tx.execute(s -> {
            if(caja!=null)caja.bloquear();
            PedidoModel pedido=obtener(recibido.idpedido(),true);
            Intento intento=intentos.buscar(recibido.id()).orElseThrow();
            if (!intento.comercio().equals(config.comercio) || intento.sandbox() != config.sandbox)
                throw new AccessDeniedException("El pago pertenece a otro ambiente o comercio.");
            if (!intento.comercio().equals(datos.path("response").path("merchant").path("merchantCode").asString("")))
                throw new AccessDeniedException("El comercio de la respuesta no coincide.");
            String codigo=datos.path("code").asString("");
            if (!"00".equals(codigo)) {
                if (consulta && config.demo && config.sandbox && "MC".equals(codigo)) {
                    var ordenes=datos.path("response").path("order");
                    if (!ordenes.isArray() || ordenes.size()!=1) throw new AccessDeniedException("Respuesta de consulta no compatible.");
                    var orden=ordenes.get(0);
                    if (!intento.orden().equals(orden.path("orderNumber").asString(""))
                            || !"Denegado".equalsIgnoreCase(orden.path("stateMessage").asString(""))
                            || !orden.path("codeAuth").asString("").isBlank()
                            || !orden.path("uniqueId").asString("").isBlank())
                        throw new AccessDeniedException("No se pudo descartar una autorización del intento.");
                    intentos.rechazado(intento.id());
                }
                if (!consulta && !codigo.isBlank() && !"021".equals(codigo) && !"COMMUNICATION_ERROR".equals(codigo))
                    intentos.rechazado(intento.id());
                return resumen(pedido);
            }
            JsonNode ordenes=datos.path("response").path("order");
            if (!ordenes.isArray() || ordenes.size() != 1) throw new IllegalArgumentException("Respuesta de pago no compatible.");
            JsonNode orden=ordenes.get(0);
            BigDecimal monto;
            try { monto=new BigDecimal(orden.path("amount").asString("")).setScale(2,RoundingMode.UNNECESSARY); }
            catch (NumberFormatException | ArithmeticException ex) { throw new IllegalArgumentException("Monto de pago inválido."); }
            if (!intento.orden().equals(orden.path("orderNumber").asString(""))
                    || !"PEN".equals(orden.path("currency").asString("")) || monto.compareTo(intento.monto()) != 0)
                throw new AccessDeniedException("Los datos del pago no coinciden con el pedido.");
            if (consulta && "Expirado".equalsIgnoreCase(orden.path("stateMessage").asString(""))
                    && orden.path("codeAuth").asString("").isBlank()
                    && ("PENDIENTE".equals(intento.estado()) || "CREANDO".equals(intento.estado()))) {
                intentos.rechazado(intento.id());
                return resumen(pedido);
            }
            String referencia=orden.path("uniqueId").asString("");
            if (referencia.isBlank() || referencia.length()>100 || orden.path("codeAuth").asString("").isBlank()
                    || !"Autorizado".equalsIgnoreCase(orden.path("stateMessage").asString("")))
                throw new IllegalStateException("El pago todavía no tiene una autorización confirmada.");
            if ("APROBADO".equals(intento.estado())) {
                if (!referencia.equals(intento.referencia())) throw new IllegalStateException("El pago requiere revisión en Caja.");
                return resumen(pedido);
            }
            if (!"PENDIENTE".equals(intento.estado()) && !"CREANDO".equals(intento.estado()))
                throw new IllegalStateException("El intento tiene otro resultado. Revisa la operación en Izipay.");
            if (total(pedido).compareTo(intento.total())!=0) throw new IllegalStateException("El total del pedido cambió. Revisa el pago en Caja.");
            var pago=intento.efectivo().signum()>0
                    ? pagoService.registrarCobroMixto(pedido.getIdpedido(),monto,intento.efectivo(),intento.recibido(),intento.idusuario())
                    : pagoService.registrarCobroIzipay(pedido.getIdpedido(),monto,intento.idusuario());
            intentos.aprobado(intento.id(),pago.idpago(),referencia);
            return resumen(pedido);
        });
    }

    private Estado resumen(PedidoModel pedido) {
        Intento ultimo=config.disponible() ? (cuentas==null ? intentos.ultimo(pedido.getIdpedido()) : cuentas.ultimoIntento(pedido)).orElse(null) : null;
        String estado=pedido.getEstado().getNombre();
        if (!"CANCELADO".equals(estado) && ultimo!=null && ("ENTREGADO".equals(estado) || "APROBADO".equals(ultimo.estado())
                || "PENDIENTE".equals(ultimo.estado()) || "CREANDO".equals(ultimo.estado()))) estado=ultimo.estado();
        if(cuentas!=null && pedido.getCuentaMesa()!=null && "ENTREGADO".equals(pedido.getEstado().getNombre())
                && !cuentas.cobrable(pedido) && (ultimo==null || !java.util.Set.of("CREANDO","PENDIENTE").contains(ultimo.estado())))
            estado="CUENTA_PENDIENTE";
        RegistroPagoCobranza.Confirmacion pago=!"CANCELADO".equals(estado) && ultimo!=null && ultimo.idpago()!=null
                ? new RegistroPagoCobranza.Confirmacion(ultimo.idpago(),pedido.getIdpedido(),
                    ultimo.efectivo().signum()>0?RegistroPagoCobranza.Metodo.MIXTO:RegistroPagoCobranza.Metodo.IZIPAY,
                    ultimo.total(),ultimo.vuelto(),ultimo.efectivo(),ultimo.monto()) : null;
        var facturacion=new HashMap<String,String>();
        if (!config.demo && pedido.getCliente()!=null && (pedido.getCuentaMesa()==null || UsuarioPrincipal.actual()!=null)) {
            var cliente=pedido.getCliente();
            if (cliente.getDni()!=null && cliente.getDni().matches("[0-9]{8}")) facturacion.put("document",cliente.getDni());
            if (cliente.getTelefono()!=null && cliente.getTelefono().matches("[0-9]{7,15}")) facturacion.put("phoneNumber",cliente.getTelefono());
        }
        return new Estado(config.disponible(),config.sandbox,pedido.getIdpedido(),total(pedido),estado,pago,
                config.demo,Map.copyOf(facturacion),ultimo==null?BigDecimal.ZERO:ultimo.efectivo(),
                ultimo==null?total(pedido):ultimo.monto(),ultimo==null?BigDecimal.ZERO:ultimo.vuelto());
    }

    private PedidoModel obtener(int id, boolean bloqueo) {
        if(bloqueo && cuentas!=null) return cuentas.bloquearPedido(id);
        return (bloqueo ? pedidos.findByIdForUpdate(id) : pedidos.findById(id))
                .orElseThrow(() -> new NoSuchElementException("Pedido no encontrado."));
    }
    private BigDecimal total(PedidoModel p) {
        BigDecimal monto=cuentas!=null ? cuentas.total(p).setScale(2,RoundingMode.UNNECESSARY) : p.getDetalles().stream().map(d -> d.getPrecioUnitario().multiply(BigDecimal.valueOf(d.getCantidad())))
                .reduce(BigDecimal.ZERO,BigDecimal::add).setScale(2,RoundingMode.UNNECESSARY);
        if (monto.signum()<=0 || monto.compareTo(new BigDecimal("99999999.99"))>0)
            throw new IllegalStateException("El total está fuera del rango de cobro.");
        return monto;
    }
}
