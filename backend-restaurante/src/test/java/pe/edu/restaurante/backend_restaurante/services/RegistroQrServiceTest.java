package pe.edu.restaurante.backend_restaurante.services;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import pe.edu.restaurante.backend_restaurante.controllers.CartaController;
import pe.edu.restaurante.backend_restaurante.controllers.ApiExceptionHandler;
import pe.edu.restaurante.backend_restaurante.dto.SolicitudPedidoQr;
import pe.edu.restaurante.backend_restaurante.models.PedidoModel;

class RegistroQrServiceTest {
    private final AtomicInteger creados = new AtomicInteger();
    private final AtomicInteger fallos = new AtomicInteger();
    private final String clave = "0123456789abcdef0123456789abcdef";
    private final SolicitudPedidoQr datos = new SolicitudPedidoQr("CLIENTE PRUEBA","12345678","",
            List.of(new SolicitudPedidoQr.Linea(1,2)));
    private RegistroQrService servicio;
    private SeguimientoQrService seguimiento;

    @BeforeEach void preparar() {
        seguimiento=new SeguimientoQrService(null);
        PedidoService pedidos=new PedidoService(){
            @Override public PedidoModel registrarSolicitudQr(Integer mesa,SolicitudPedidoQr solicitud) {
                if(fallos.getAndUpdate(n->Math.max(0,n-1))>0) throw new IllegalArgumentException("Producto no disponible");
                var pedido=new PedidoModel();pedido.setIdpedido(creados.incrementAndGet());return pedido;
            }
        };
        servicio=new RegistroQrService(pedidos,seguimiento);
    }

    @Test void repetirEnvioDevuelveElMismoPedido() {
        var sesion=new MockHttpSession();
        var primero=servicio.registrar(1,datos,clave,sesion);
        var repetido=servicio.registrar(1,datos,clave,sesion);
        assertEquals(primero.idpedido(),repetido.idpedido());assertTrue(repetido.repetido());
        assertFalse(primero.repetido());assertEquals(1,creados.get());
    }

    @Test void cambiarDatosOMesaConLaMismaClaveEsConflicto() {
        var sesion=new MockHttpSession();servicio.registrar(1,datos,clave,sesion);
        assertThrows(IllegalStateException.class,()->servicio.registrar(2,datos,clave,sesion));
        var otros=new SolicitudPedidoQr("OTRO CLIENTE","87654321","",datos.productos());
        assertThrows(IllegalStateException.class,()->servicio.registrar(1,otros,clave,sesion));
        assertEquals(1,creados.get());
    }

    @Test void nuevoEnvioIntencionalPermitePedirLoMismo() {
        var sesion=new MockHttpSession();servicio.registrar(1,datos,clave,sesion);
        var nuevo=servicio.registrar(1,datos,"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",sesion);
        assertFalse(nuevo.repetido());assertEquals(2,creados.get());
    }

    @Test void lasClavesSonIndependientesEntreNavegadores() {
        servicio.registrar(1,datos,clave,new MockHttpSession());
        servicio.registrar(1,datos,clave,new MockHttpSession());assertEquals(2,creados.get());
    }

    @Test void falloNoSeGuardaComoEnvioExitoso() {
        var sesion=new MockHttpSession();fallos.set(1);
        assertThrows(IllegalArgumentException.class,()->servicio.registrar(1,datos,clave,sesion));
        assertFalse(servicio.registrar(1,datos,clave,sesion).repetido());assertEquals(1,creados.get());
    }

    @Test void claveInvalidaNoCreaPedidos() {
        for(String valor:new String[]{"", "abc", "x".repeat(32)}) {
            assertThrows(IllegalArgumentException.class,()->servicio.registrar(1,datos,valor,new MockHttpSession()));
        }
        assertThrows(IllegalArgumentException.class,()->servicio.registrar(1,datos,null,new MockHttpSession()));
        assertEquals(0,creados.get());
    }

    @Test void enviosConcurrentesNoDuplican() throws Exception {
        var sesion=new MockHttpSession();
        try(var ejecutor=Executors.newFixedThreadPool(4)) {
            Callable<RegistroQrService.Resultado> enviar=()->servicio.registrar(1,datos,clave,sesion);
            var resultados=ejecutor.invokeAll(List.of(enviar,enviar,enviar,enviar));
            for(var resultado:resultados) assertEquals(1,resultado.get().idpedido());
        }
        assertEquals(1,creados.get());
    }

    @Test void controladorRetornaCreadoYDespuesReutilizaLaRespuesta() throws Exception {
        var mvc=MockMvcBuilders.standaloneSetup(new CartaController(null,null,null,servicio,null,seguimiento))
                .setControllerAdvice(new ApiExceptionHandler()).build();
        var sesion=new MockHttpSession();
        String cuerpo="{\"nombre\":\"Cliente\",\"dni\":\"12345678\",\"productos\":[{\"idproducto\":1,\"cantidad\":2}]}";
        mvc.perform(post("/carta-publica/1/pedidos").session(sesion).header("Idempotency-Key",clave)
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.idpedido").value(1));
        mvc.perform(post("/carta-publica/1/pedidos").session(sesion).header("Idempotency-Key",clave)
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo)).andExpect(status().isOk())
                .andExpect(jsonPath("$.idpedido").value(1));
        assertEquals(1,creados.get());
    }
}
