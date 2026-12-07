package pe.edu.restaurante.backend_restaurante.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.List;
import jakarta.servlet.Filter;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import pe.edu.restaurante.backend_restaurante.config.SecurityConfig;
import pe.edu.restaurante.backend_restaurante.dto.OpcionSesion;

class DniAccesoTest {
    private AnnotationConfigWebApplicationContext contexto;
    private MockMvc mvc;

    @BeforeEach void preparar() {
        contexto = new AnnotationConfigWebApplicationContext();
        contexto.setServletContext(new MockServletContext());
        contexto.register(Configuracion.class);
        contexto.refresh();
        mvc = MockMvcBuilders.webAppContextSetup(contexto)
                .addFilters(contexto.getBean("springSecurityFilterChain", Filter.class)).build();
    }

    @AfterEach void cerrar() { if (contexto != null) contexto.close(); }

    private Cookie csrf() throws Exception {
        return mvc.perform(get("/carta-publica/csrf")).andExpect(status().isOk())
                .andReturn().getResponse().getCookie("XSRF-TOKEN");
    }

    private MockHttpSession sesion(String rol, String opcion) {
        var principal = new UsuarioPrincipal(9, "Personal", "personal", "", List.of(rol),
                List.of(new OpcionSesion(1, "Opción", opcion, 1)));
        var sesion = new MockHttpSession();
        sesion.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                new SecurityContextImpl(new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities())));
        return sesion;
    }

    @Test void listaPropiaLlegaAlControladorSinLogin() throws Exception {
        mvc.perform(get("/carta-publica/1/mis-pedidos")).andExpect(status().isOk());
    }

    @Test void elEstadoDeCuentaEsPublicoPeroNoPermiteModificarLaCuenta() throws Exception {
        mvc.perform(get("/carta-publica/1/cuenta")).andExpect(status().isOk());
        mvc.perform(post("/carta-publica/1/cuenta")).andExpect(status().isForbidden());
        mvc.perform(get("/clientes/dni/12345678")).andExpect(status().isUnauthorized());
    }

    @Test void permiteElFrontendDeLaPcYLaRedLocalPeroNoOrigenesAjenos() throws Exception {
        for(var origen:pe.edu.restaurante.backend_restaurante.services.RedLocalService.origenesFrontend())
            mvc.perform(get("/carta-publica/1/cuenta").header("Origin",origen))
                    .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin",origen));
        mvc.perform(get("/carta-publica/1/cuenta").header("Origin","https://sitio-ajeno.invalid"))
                .andExpect(status().isForbidden());
    }

    @Test void seguimientoPublicoLlegaAlControladorSinLogin() throws Exception {
        mvc.perform(get("/carta-publica/1/pedidos/88/estado")).andExpect(status().isOk());
    }

    @Test void seguimientoNoHabilitaOtrasOperacionesPublicas() throws Exception {
        mvc.perform(get("/pedidos/88")).andExpect(status().isUnauthorized());
        mvc.perform(post("/carta-publica/1/pedidos/88/estado")).andExpect(status().isForbidden());
    }

    @Test void qrPublicoPermiteConsultaConCsrf() throws Exception {
        Cookie token = csrf();
        mvc.perform(post("/carta-publica/1/consulta-dni").cookie(token).header("X-XSRF-TOKEN", token.getValue()))
                .andExpect(status().isOk());
    }

    @Test void qrPublicoRechazaConsultaSinCsrf() throws Exception {
        mvc.perform(post("/carta-publica/1/consulta-dni")).andExpect(status().isForbidden());
    }

    @Test void consultaInternaExigeSesion() throws Exception {
        Cookie token = csrf();
        mvc.perform(post("/clientes/consulta-dni").cookie(token).header("X-XSRF-TOKEN", token.getValue()))
                .andExpect(status().isUnauthorized());
    }

    @Test void soloAccesoOperativoAutorizadoConsultaClientesInternos() throws Exception {
        Cookie token = csrf();
        for (String rol : List.of("MESERO", "ADMINISTRADOR")) {
            mvc.perform(post("/clientes/consulta-dni").session(sesion(rol, "/pedidos"))
                    .cookie(token).header("X-XSRF-TOKEN", token.getValue())).andExpect(status().isOk());
        }
        mvc.perform(post("/clientes/consulta-dni").session(sesion("COCINERO", "/cocina"))
                .cookie(token).header("X-XSRF-TOKEN", token.getValue())).andExpect(status().isForbidden());
        mvc.perform(post("/clientes/consulta-dni").session(sesion("CAJERO", "/cobranza"))
                .cookie(token).header("X-XSRF-TOKEN", token.getValue())).andExpect(status().isForbidden());
    }

    @Test void confirmarEntregaExigeMeseroConSeguimientoOAdministrador() throws Exception {
        Cookie token=csrf();
        mvc.perform(put("/pedidos/88/entregar").cookie(token).header("X-XSRF-TOKEN",token.getValue()))
                .andExpect(status().isUnauthorized());
        for(String rol:List.of("MESERO","ADMINISTRADOR")) {
            mvc.perform(put("/pedidos/88/entregar").session(sesion(rol,"/seguimiento"))
                    .cookie(token).header("X-XSRF-TOKEN",token.getValue())).andExpect(status().isOk());
        }
        for(String rol:List.of("COCINERO","CAJERO")) {
            mvc.perform(put("/pedidos/88/entregar").session(sesion(rol,"/seguimiento"))
                    .cookie(token).header("X-XSRF-TOKEN",token.getValue())).andExpect(status().isForbidden());
        }
        mvc.perform(put("/pedidos/88/entregar").session(sesion("MESERO","/pedidos"))
                .cookie(token).header("X-XSRF-TOKEN",token.getValue())).andExpect(status().isForbidden());
        mvc.perform(put("/pedidos/88/entregar").session(sesion("MESERO","/seguimiento")))
                .andExpect(status().isForbidden());
    }

    @Test void izipaySeparaCajaClienteYWebhookConCsrfLimitado() throws Exception {
        Cookie token=csrf();String ruta="/cobranza/pedidos/88/izipay";
        mvc.perform(get(ruta)).andExpect(status().isUnauthorized());
        mvc.perform(get(ruta).session(sesion("CAJERO","/cobranza"))).andExpect(status().isOk());
        mvc.perform(get(ruta).session(sesion("MESERO","/seguimiento"))).andExpect(status().isForbidden());
        mvc.perform(post(ruta+"/iniciar").session(sesion("CAJERO","/cobranza"))).andExpect(status().isForbidden());
        mvc.perform(post(ruta+"/iniciar").session(sesion("CAJERO","/cobranza"))
                .cookie(token).header("X-XSRF-TOKEN",token.getValue())).andExpect(status().isOk());
        mvc.perform(get("/carta-publica/1/pedidos/88/izipay")).andExpect(status().isOk());
        mvc.perform(post("/carta-publica/1/pedidos/88/izipay/iniciar")).andExpect(status().isForbidden());
        mvc.perform(post("/carta-publica/1/pedidos/88/izipay/iniciar")
                .cookie(token).header("X-XSRF-TOKEN",token.getValue())).andExpect(status().isOk());
        mvc.perform(post("/pagos-izipay/notificaciones")).andExpect(status().isOk());
    }

    @Test void cajaYEstadisticasExigenPermisoDeCobranzaYCambiosConCsrf() throws Exception {
        var token=csrf();
        for(String ruta:List.of("/cobranza/caja","/cobranza/estadisticas")) {
            mvc.perform(get(ruta)).andExpect(status().isUnauthorized());
            mvc.perform(get(ruta).session(sesion("MESERO","/pedidos"))).andExpect(status().isForbidden());
            mvc.perform(get(ruta).session(sesion("CAJERO","/cobranza"))).andExpect(status().isOk());
        }
        for(String accion:List.of("abrir","movimientos","cerrar")) {
            String ruta="/cobranza/caja/"+accion;
            mvc.perform(post(ruta).session(sesion("CAJERO","/cobranza"))).andExpect(status().isForbidden());
            mvc.perform(post(ruta).session(sesion("COCINERO","/cocina")).cookie(token).header("X-XSRF-TOKEN",token.getValue())).andExpect(status().isForbidden());
            mvc.perform(post(ruta).session(sesion("CAJERO","/cobranza")).cookie(token).header("X-XSRF-TOKEN",token.getValue())).andExpect(status().isOk());
        }
    }

    @Test void cancelacionesRestringenEvidenciaDecisionesYCambios() throws Exception {
        var token=csrf();
        for(String ruta:List.of("/cancelaciones","/cancelaciones/1/evidencia")) {
            mvc.perform(get(ruta)).andExpect(status().isUnauthorized());
            mvc.perform(get(ruta).session(sesion("COCINERO","/cocina"))).andExpect(status().isForbidden());
            mvc.perform(get(ruta).session(sesion("MESERO","/seguimiento"))).andExpect(status().isOk());
        }
        mvc.perform(get("/cancelaciones/pausados").session(sesion("COCINERO","/cocina"))).andExpect(status().isOk());
        for(String ruta:List.of("/cancelaciones/1/resolver")) {
            mvc.perform(put(ruta).session(sesion("ADMINISTRADOR","/seguimiento"))).andExpect(status().isForbidden());
            mvc.perform(put(ruta).session(sesion("MESERO","/seguimiento")).cookie(token).header("X-XSRF-TOKEN",token.getValue())).andExpect(status().isForbidden());
            mvc.perform(put(ruta).session(sesion("ADMINISTRADOR","/seguimiento")).cookie(token).header("X-XSRF-TOKEN",token.getValue())).andExpect(status().isOk());
        }
        mvc.perform(get("/cobranza/devoluciones").session(sesion("CAJERO","/cobranza"))).andExpect(status().isForbidden());
    }

    @Configuration
    @EnableWebMvc
    @Import(SecurityConfig.class)
    static class Configuracion {
        @Bean UsuarioDetailsService usuarios() { return new UsuarioDetailsService(null, null); }
        @Bean PasswordEncoder claves() { return Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8(); }
        @Bean Rutas rutas() { return new Rutas(); }
    }

    @RestController
    static class Rutas {
        @GetMapping({"/cancelaciones","/cancelaciones/{id}/evidencia","/cancelaciones/pausados"}) String cancelaciones(){return "ok";}
        @PutMapping({"/cancelaciones/{id}/resolver"}) String resolverCancelacion(){return "ok";}

        @GetMapping({"/cobranza/caja","/cobranza/estadisticas"}) String caja(){return "ok";}
        @PostMapping({"/cobranza/caja/abrir","/cobranza/caja/movimientos","/cobranza/caja/cerrar"}) String cambiarCaja(){return "ok";}
        @GetMapping({"/cobranza/pedidos/{idpedido}/izipay","/carta-publica/{mesa}/pedidos/{idpedido}/izipay"}) String estadoIzipay(){return "ok";}
        @PostMapping({"/cobranza/pedidos/{idpedido}/izipay/iniciar","/carta-publica/{mesa}/pedidos/{idpedido}/izipay/iniciar","/pagos-izipay/notificaciones"}) String inicioIzipay(){return "ok";}

        @PutMapping("/pedidos/{idpedido}/entregar") String entregar() { return "ok"; }
        @GetMapping("/carta-publica/{mesa}/mis-pedidos") String misPedidos() { return "ok"; }
        @GetMapping("/carta-publica/{mesa}/cuenta") String cuenta() { return "ok"; }
        @GetMapping("/carta-publica/{mesa}/pedidos/{idpedido}/estado") String estado() { return "ok"; }
        @GetMapping("/carta-publica/csrf") String csrf(CsrfToken token) { token.getToken(); return ""; }
        @PostMapping({"/clientes/consulta-dni", "/carta-publica/{mesa}/consulta-dni"}) String consultar() { return "ok"; }
    }
}
