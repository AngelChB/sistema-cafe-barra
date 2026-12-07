package pe.edu.restaurante.backend_restaurante.services;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.lang.reflect.Proxy;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import pe.edu.restaurante.backend_restaurante.controllers.ApiExceptionHandler;
import pe.edu.restaurante.backend_restaurante.controllers.CartaController;
import pe.edu.restaurante.backend_restaurante.dto.EstadoPedidoQr;
import pe.edu.restaurante.backend_restaurante.dto.SolicitudPedidoQr;
import pe.edu.restaurante.backend_restaurante.models.PedidoModel;
import pe.edu.restaurante.backend_restaurante.repositories.IPedidoRepository;
import tools.jackson.databind.json.JsonMapper;

class SeguimientoQrServiceTest {
    private SeguimientoQrService servicio;
    private MockMvc mvc;
    private final AtomicReference<String> estado = new AtomicReference<>("POR_CONFIRMAR");
    private int consultas;

    @BeforeEach void preparar() {
        var repositorio=(IPedidoRepository)Proxy.newProxyInstance(IPedidoRepository.class.getClassLoader(),
                new Class<?>[]{IPedidoRepository.class},(obj,metodo,args)->{
                    assertEquals("consultarEstadoQr",metodo.getName(),"Solo se consulta la proyección pública");
                    consultas++;
                    if(!Integer.valueOf(1).equals(args[0]) || !Integer.valueOf(88).equals(args[1])) return Optional.empty();
                    return Optional.of(new EstadoPedidoQr(88,1,estado.get()));
                });
        servicio=new SeguimientoQrService(repositorio);
        PedidoService registro=new PedidoService(){
            @Override public PedidoModel registrarSolicitudQr(Integer numero, SolicitudPedidoQr solicitud) {
                var pedido=new PedidoModel();pedido.setIdpedido(88);return pedido;
            }
        };
        mvc=MockMvcBuilders.standaloneSetup(new CartaController(null,null,null,new RegistroQrService(registro,servicio),null,servicio))
                .setControllerAdvice(new ApiExceptionHandler()).build();
    }

    @Test void noPermiteConsultarSinSesionOSinPedidoPropio() {
        assertThrows(NoSuchElementException.class,()->servicio.consultar(1,88,null));
        assertThrows(NoSuchElementException.class,()->servicio.consultar(1,88,new MockHttpSession()));
        assertEquals(0,consultas);
    }

    @Test void distingueUsuariosYMesasSinRevelarExistencia() {
        var cliente=new MockHttpSession();servicio.registrarAcceso(cliente,88);
        assertThrows(NoSuchElementException.class,()->servicio.consultar(1,88,new MockHttpSession()));
        assertThrows(NoSuchElementException.class,()->servicio.consultar(1,89,cliente));
        assertThrows(NoSuchElementException.class,()->servicio.consultar(2,88,cliente));
        assertEquals(1,consultas);
    }

    @Test void devuelveCadaCambioRealDeEstadoDelPedido() {
        var cliente=new MockHttpSession();servicio.registrarAcceso(cliente,88);
        for(String siguiente:new String[]{"POR_CONFIRMAR","PENDIENTE","EN_PREPARACION","LISTO","EN_CAMINO","ENTREGADO","PAGADO","CANCELADO"}) {
            estado.set(siguiente);assertEquals(siguiente,servicio.consultar(1,88,cliente).estado());
        }
    }

    @Test void registrarOtroPedidoNoRetiraAccesoAlAnterior() {
        var cliente=new MockHttpSession();servicio.registrarAcceso(cliente,88);servicio.registrarAcceso(cliente,89);
        assertEquals(88,servicio.consultar(1,88,cliente).idpedido());
        assertThrows(NoSuchElementException.class,()->servicio.consultar(1,89,cliente));
        assertEquals(2,consultas,"El segundo id está autorizado aunque el repositorio de prueba no lo encuentra");
    }

    @Test void dtoSoloExponeCodigoMesaYEstado() {
        var cliente=new MockHttpSession();servicio.registrarAcceso(cliente,88);
        var json=JsonMapper.builder().build().readTree(JsonMapper.builder().build().writeValueAsString(servicio.consultar(1,88,cliente)));
        assertEquals(3,json.size());assertEquals(88,json.path("idpedido").asInt());
        assertFalse(json.has("cliente"));assertFalse(json.has("dni"));assertFalse(json.has("usuario"));
    }

    @Test void registroConcedeAccesoYLaRecargaLoConserva() throws Exception {
        var resultado=mvc.perform(post("/carta-publica/1/pedidos").header("Idempotency-Key","0123456789abcdef0123456789abcdef").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Cliente\",\"dni\":\"12345678\",\"productos\":[]}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.idpedido").value(88)).andReturn();
        var sesion=(MockHttpSession)resultado.getRequest().getSession(false);
        assertNotNull(sesion);
        mvc.perform(get("/carta-publica/1/pedidos/88/estado").session(sesion))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
                .andExpect(jsonPath("$.estado").value("POR_CONFIRMAR"));
        estado.set("EN_PREPARACION");
        mvc.perform(get("/carta-publica/1/pedidos/88/estado").session(sesion))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("EN_PREPARACION"));
    }

    @Test void enlaceEnOtroNavegadorNoEntregaDatos() throws Exception {
        mvc.perform(get("/carta-publica/1/pedidos/88/estado")).andExpect(status().isNotFound());
        assertEquals(0,consultas);
    }
}
