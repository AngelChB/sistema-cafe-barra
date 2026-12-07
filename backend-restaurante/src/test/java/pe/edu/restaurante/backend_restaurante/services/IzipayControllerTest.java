package pe.edu.restaurante.backend_restaurante.services;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.*;
import org.springframework.transaction.support.SimpleTransactionStatus;
import pe.edu.restaurante.backend_restaurante.controllers.*;
import pe.edu.restaurante.backend_restaurante.dto.EstadoPedidoQr;
import pe.edu.restaurante.backend_restaurante.dto.IzipayDatos.*;
import pe.edu.restaurante.backend_restaurante.repositories.IPedidoRepository;

class IzipayControllerTest {
    @Test void todasLasRutasPublicasExigenPedidoPropioDeLaMesaYSesion() throws Exception {
        var repo=(IPedidoRepository)Proxy.newProxyInstance(IPedidoRepository.class.getClassLoader(),new Class<?>[]{IPedidoRepository.class},
                (o,m,a)->Optional.of(new EstadoPedidoQr((Integer)a[1],(Integer)a[0],"ENTREGADO")));
        var propios=new SeguimientoQrService(repo);
        int[] llamadas={0};
        var tx=new PlatformTransactionManager(){public TransactionStatus getTransaction(TransactionDefinition d){return new SimpleTransactionStatus();} public void commit(TransactionStatus s){}public void rollback(TransactionStatus s){}};
        var servicio=new IzipayService(null,null,null,null,null,null,null,tx){
            @Override public Estado estado(int p){llamadas[0]++;return new Estado(false,true,p,BigDecimal.TEN,"ENTREGADO",null);}
            @Override public Sesion iniciar(int p,Inicio d){llamadas[0]++;return new Sesion("i","t","rsa","url",java.util.Map.of());}
            @Override public Estado confirmar(Integer p,Resultado d){return estado(p);}
            @Override public Estado verificar(int p){return estado(p);}
        };
        var mvc=MockMvcBuilders.standaloneSetup(new IzipayController(servicio,propios)).setControllerAdvice(new ApiExceptionHandler()).build();
        String ruta="/carta-publica/1/pedidos/10/izipay";
        mvc.perform(get(ruta)).andExpect(status().isNotFound());
        for(String accion:new String[]{"iniciar","resultado","verificar"})
            mvc.perform(post(ruta+"/"+accion).contentType("application/json").content("{}")) .andExpect(status().isNotFound());
        assertEquals(0,llamadas[0]);
        var sesion=new MockHttpSession();propios.registrarAcceso(sesion,10);
        mvc.perform(get(ruta).session(sesion)).andExpect(status().isOk());assertEquals(1,llamadas[0]);
        mvc.perform(post(ruta+"/iniciar").session(sesion).contentType("application/json")
                .content("{\"totalEsperado\":25,\"efectivo\":10,\"recibido\":10,\"efectivoConfirmado\":true}"))
                .andExpect(status().isForbidden());assertEquals(1,llamadas[0]);
        mvc.perform(get("/carta-publica/1/pedidos/11/izipay").session(sesion)).andExpect(status().isNotFound());
    }
}
