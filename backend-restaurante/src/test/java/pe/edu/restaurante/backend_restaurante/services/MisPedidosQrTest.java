package pe.edu.restaurante.backend_restaurante.services;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.ArrayList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import pe.edu.restaurante.backend_restaurante.controllers.CartaController;
import pe.edu.restaurante.backend_restaurante.dto.PedidoQrCabecera;
import pe.edu.restaurante.backend_restaurante.dto.LineaPedidoQr;
import pe.edu.restaurante.backend_restaurante.repositories.IPedidoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.IMesaRepository;
import tools.jackson.databind.json.JsonMapper;

class MisPedidosQrTest {
    private SeguimientoQrService servicio;
    private int consultas;
    private final List<PedidoQrCabecera> cabeceras = new ArrayList<>();

    @BeforeEach void preparar() {
        cabeceras.add(new PedidoQrCabecera(88,1,LocalDateTime.of(2026,11,18,12,0),"PENDIENTE"));
        cabeceras.add(new PedidoQrCabecera(89,1,LocalDateTime.of(2026,11,18,12,5),"POR_CONFIRMAR"));
        cabeceras.add(new PedidoQrCabecera(90,2,LocalDateTime.of(2026,11,18,12,10),"PAGADO"));
        var repo=(IPedidoRepository)Proxy.newProxyInstance(IPedidoRepository.class.getClassLoader(),
                new Class<?>[]{IPedidoRepository.class},(obj,metodo,args)->{
                    consultas++;
                    @SuppressWarnings("unchecked") var ids=(Set<Integer>)args[1];
                    if(metodo.getName().equals("listarPropiosQr")) {
                        return cabeceras.stream().filter(p->p.mesa().equals(args[0]) && ids.contains(p.idpedido())).toList();
                    }
                    assertEquals("listarLineasPropiasQr",metodo.getName());
                    return cabeceras.stream().filter(p->p.mesa().equals(args[0]) && ids.contains(p.idpedido()))
                            .map(p->new LineaPedidoQr(p.idpedido(),"Café",2,new BigDecimal("8.00"))).toList();
                });
        servicio=new SeguimientoQrService(repo);
    }

    @Test void sinSesionOSinPedidosNoConsultaDatos() {
        assertTrue(servicio.listarPropios(1,null).isEmpty());
        assertTrue(servicio.listarPropios(1,new MockHttpSession()).isEmpty());assertEquals(0,consultas);
    }

    @Test void mismaMesaNoDaAccesoALosPedidosDeOtroCliente() {
        var a=new MockHttpSession();var b=new MockHttpSession();
        servicio.registrarAcceso(a,88);servicio.registrarAcceso(b,89);
        assertEquals(List.of(88),servicio.listarPropios(1,a).stream().map(p->p.idpedido()).toList());
        assertEquals(List.of(89),servicio.listarPropios(1,b).stream().map(p->p.idpedido()).toList());
    }

    @Test void conservaVariosPedidosPropiosYRespetaLaMesa() {
        var sesion=new MockHttpSession();for(int id:List.of(88,89,90))servicio.registrarAcceso(sesion,id);
        assertEquals(2,servicio.listarPropios(1,sesion).size());
        assertEquals(List.of(90),servicio.listarPropios(2,sesion).stream().map(p->p.idpedido()).toList());
    }

    @Test void muestraProductosYPreciosDelDetalleSinDatosPersonales() {
        var sesion=new MockHttpSession();servicio.registrarAcceso(sesion,88);
        var resultado=servicio.listarPropios(1,sesion).getFirst();
        assertEquals(new BigDecimal("16.00"),resultado.total());assertEquals("Café",resultado.productos().getFirst().nombre());
        var json=JsonMapper.builder().build().readTree(JsonMapper.builder().build().writeValueAsString(resultado));
        assertFalse(json.has("cliente"));assertFalse(json.has("dni"));assertFalse(json.has("usuario"));
    }

    @Test void estadosActualizadosYTerminadosSiguenEnElHistorial() {
        var sesion=new MockHttpSession();servicio.registrarAcceso(sesion,88);
        for(String estado:List.of("EN_PREPARACION","EN_CAMINO","ENTREGADO","PAGADO","CANCELADO")) {
            cabeceras.set(0,new PedidoQrCabecera(88,1,cabeceras.getFirst().fecha(),estado));
            assertEquals(estado,servicio.listarPropios(1,sesion).getFirst().estado());
        }
    }

    @Test void endpointNoCreaSesionYNoPermiteGuardarLaListaEnCache() throws Exception {
        var mesas=(IMesaRepository)Proxy.newProxyInstance(IMesaRepository.class.getClassLoader(),
                new Class<?>[]{IMesaRepository.class},(obj,metodo,args)->true);
        var mvc=MockMvcBuilders.standaloneSetup(new CartaController(mesas,null,null,null,null,servicio)).build();
        var resultado=mvc.perform(get("/carta-publica/1/mis-pedidos")).andExpect(status().isOk())
                .andExpect(content().json("[]")).andExpect(header().string("Cache-Control","no-store")).andReturn();
        assertNull(resultado.getRequest().getSession(false));
    }
}
