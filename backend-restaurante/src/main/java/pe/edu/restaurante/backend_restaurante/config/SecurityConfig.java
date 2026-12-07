package pe.edu.restaurante.backend_restaurante.config;

import java.util.List;

import org.springframework.boot.web.servlet.ServletListenerRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationManagers;
import org.springframework.security.authorization.AuthorityAuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.RegisterSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.session.ConcurrentSessionFilter;
import org.springframework.security.web.session.HttpSessionEventPublisher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import org.springframework.http.HttpStatus;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;

import pe.edu.restaurante.backend_restaurante.security.RestAccessDeniedHandler;
import pe.edu.restaurante.backend_restaurante.security.RestAuthenticationEntryPoint;
import pe.edu.restaurante.backend_restaurante.security.RestSesionExpiradaStrategy;
import pe.edu.restaurante.backend_restaurante.security.UsuarioDetailsService;
import pe.edu.restaurante.backend_restaurante.security.UsuarioPrincipal;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain cadenaFiltros(HttpSecurity http,
            SessionAuthenticationStrategy estrategiaSesion,
            SecurityContextRepository repositorioContexto,
            CorsConfigurationSource fuenteCors,
            SessionRegistry registroSesiones, CookieCsrfTokenRepository repositorioCsrf) throws Exception {

        AuthorizationManager<RequestAuthorizationContext> administrador = AuthorizationManagers.allOf(
                (autenticacion, contexto) -> accesoOperativo(autenticacion.get()),
                AuthorityAuthorizationManager.hasRole("ADMINISTRADOR"));
        AuthorizationManager<RequestAuthorizationContext> cobranza = conOpciones("/cobranza");

        http
                .cors(cors -> cors.configurationSource(fuenteCors))
                .csrf(csrf -> csrf.spa().csrfTokenRepository(repositorioCsrf).ignoringRequestMatchers("/pagos-izipay/notificaciones"))
                .authorizeHttpRequests(autorizacion -> autorizacion
                        .requestMatchers(HttpMethod.POST, "/pagos-izipay/notificaciones").permitAll()
                        .requestMatchers(HttpMethod.GET, "/carta-publica/{mesa}/pedidos/{idpedido}/izipay").permitAll()
                        .requestMatchers(HttpMethod.POST,
                                "/carta-publica/{mesa}/pedidos/{idpedido}/izipay/iniciar",
                                "/carta-publica/{mesa}/pedidos/{idpedido}/izipay/resultado",
                                "/carta-publica/{mesa}/pedidos/{idpedido}/izipay/verificar").permitAll()
                        .requestMatchers(HttpMethod.GET, "/cobranza/pedidos/{idpedido}/izipay").access(cobranza)
                        .requestMatchers(HttpMethod.POST,
                                "/cobranza/pedidos/{idpedido}/izipay/iniciar",
                                "/cobranza/pedidos/{idpedido}/izipay/resultado",
                                "/cobranza/pedidos/{idpedido}/izipay/verificar").access(cobranza)
                        .requestMatchers(HttpMethod.GET, "/carta-publica/*", "/carta-publica/fotos/*", "/carta-publica/{mesa}/cuenta",
                                "/carta-publica/{mesa}/pedidos/{idpedido}/estado", "/carta-publica/{mesa}/mis-pedidos").permitAll()
                        .requestMatchers(HttpMethod.POST, "/carta-publica/{mesa}/pedidos", "/carta-publica/{mesa}/consulta-dni").permitAll()
                        .requestMatchers("/auth/csrf").permitAll()
                        .requestMatchers(HttpMethod.POST, "/auth/login", "/auth/recuperacion/solicitar",
                                "/auth/recuperacion/verificar", "/auth/recuperacion/restablecer").permitAll()
                        .requestMatchers(HttpMethod.POST, "/auth/recuperacion/enviar-verificacion").authenticated()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers(HttpMethod.GET, "/auth/sesion").authenticated()
                        .requestMatchers(HttpMethod.GET, "/cobranza/pendientes", "/cobranza/pendientes/{idpedido}",
                                "/cobranza/pagados", "/cobranza/pedidos/{idpedido}/pagos/{idpago}/comprobante",
                                "/pagos", "/pagos/**", "/comprobantes", "/comprobantes/**")
                        .access(cobranza)
                        .requestMatchers(HttpMethod.POST, "/cobranza/pendientes/{idpedido}/pago", "/pagos")
                        .access(cobranza)
                        .requestMatchers(HttpMethod.GET,"/cobranza/caja","/cobranza/estadisticas").access(cobranza)
                        .requestMatchers(HttpMethod.POST,"/cobranza/caja/abrir","/cobranza/caja/movimientos","/cobranza/caja/cerrar").access(cobranza)
                        .requestMatchers("/cobranza", "/cobranza/**").denyAll()
                        .requestMatchers(HttpMethod.GET, "/productos/fotos/{archivo}")
                        .access(AuthorizationManagers.anyOf(administrador, conOpciones("/", "/pedidos", "/cobranza")))
                        .requestMatchers(HttpMethod.GET, "/productos", "/productos/**", "/categorias", "/categorias/**")
                        .access(AuthorizationManagers.anyOf(administrador, conOpciones("/", "/pedidos")))
                        .requestMatchers(HttpMethod.GET, "/pedidos/por-confirmar")
                        .access(AuthorizationManagers.anyOf(administrador, conOpciones("/pedidos")))
                        .requestMatchers(HttpMethod.GET, "/cancelaciones/pausados")
                        .access(AuthorizationManagers.anyOf(administrador, conOpciones("/cocina", "/seguimiento", "/pedidos")))
                        .requestMatchers(HttpMethod.GET, "/cancelaciones", "/cancelaciones/{id}/evidencia")
                        .access(AuthorizationManagers.anyOf(administrador, AuthorizationManagers.allOf(conOpciones("/pedidos", "/seguimiento"), AuthorityAuthorizationManager.hasRole("MESERO"))))
                        .requestMatchers(HttpMethod.PUT, "/cancelaciones/{id}/resolver").access(administrador)
                        .requestMatchers(HttpMethod.PUT, "/pedidos/{idpedido}/cancelar")
                        .access(AuthorizationManagers.anyOf(administrador, AuthorizationManagers.allOf(conOpciones("/pedidos", "/seguimiento"), AuthorityAuthorizationManager.hasRole("MESERO"))))
                        .requestMatchers(HttpMethod.PUT, "/pedidos/{idpedido}/confirmar-qr")
                        .access(AuthorizationManagers.anyOf(administrador, AuthorizationManagers.allOf(conOpciones("/pedidos", "/seguimiento"), AuthorityAuthorizationManager.hasRole("MESERO"))))
                        .requestMatchers(HttpMethod.GET, "/pedidos", "/pedidos/{idpedido}", "/estados-pedido",
                                "/estados-pedido/**", "/detalles-pedido", "/detalles-pedido/**")
                        .access(AuthorizationManagers.anyOf(administrador, conOpciones("/pedidos", "/cocina", "/seguimiento")))
                        .requestMatchers(HttpMethod.GET, "/historial-pedidos", "/historial-pedidos/**")
                        .access(AuthorizationManagers.anyOf(administrador, conOpciones("/seguimiento")))
                        .requestMatchers(HttpMethod.GET, "/mesas", "/mesas/**", "/meseros", "/meseros/**",
                                "/cocineros", "/cocineros/**", "/clientes/dni/{dni}")
                        .access(AuthorizationManagers.anyOf(administrador, conOpciones("/pedidos")))
                        .requestMatchers(HttpMethod.POST, "/pedidos", "/clientes", "/clientes/consulta-dni")
                        .access(AuthorizationManagers.anyOf(administrador, conOpciones("/pedidos")))
                        .requestMatchers(HttpMethod.PUT, "/pedidos/{idpedido}/entregar")
                        .access(AuthorizationManagers.anyOf(administrador, AuthorizationManagers.allOf(
                                conOpciones("/seguimiento"), AuthorityAuthorizationManager.hasRole("MESERO"))))
                        .requestMatchers(HttpMethod.PUT, "/pedidos/{idpedido}/estado-cocina")
                        .access(AuthorizationManagers.anyOf(administrador, conOpciones("/cocina")))
                        .anyRequest().access(administrador))
                .sessionManagement(sesion -> sesion
                        .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                        .sessionAuthenticationStrategy(estrategiaSesion))
                .securityContext(seguridad -> seguridad
                        .securityContextRepository(repositorioContexto))
                .exceptionHandling(excepciones -> excepciones
                        .authenticationEntryPoint(new RestAuthenticationEntryPoint())
                        .accessDeniedHandler(new RestAccessDeniedHandler()))
                .logout(salida -> salida
                        .logoutUrl("/auth/logout")
                        .deleteCookies("JSESSIONID", "XSRF-TOKEN")
                        .invalidateHttpSession(true)
                        .logoutSuccessHandler(
                                new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
                .addFilterAfter(
                        new ConcurrentSessionFilter(registroSesiones, new RestSesionExpiradaStrategy()),
                        SecurityContextHolderFilter.class);

        return http.build();
    }

    private AuthorizationManager<RequestAuthorizationContext> conOpciones(String... endpoints) {
        List<String> rutas = List.of(endpoints);
        return (autenticacion, contexto) -> {
            Authentication sesion = autenticacion.get();
            return new AuthorizationDecision(accesoOperativo(sesion).isGranted()
                    && ((UsuarioPrincipal) sesion.getPrincipal()).getOpciones().stream()
                            .anyMatch(opcion -> rutas.contains(opcion.endpoint())));
        };
    }

    private AuthorizationDecision accesoOperativo(Authentication autenticacion) {
        return new AuthorizationDecision(autenticacion != null && autenticacion.isAuthenticated()
                && autenticacion.getPrincipal() instanceof UsuarioPrincipal principal
                && !principal.getRoles().isEmpty()
                && !principal.getOpciones().isEmpty());
    }

    @Bean
    public SessionRegistry registroSesiones() {
        return new SessionRegistryImpl();
    }

    @Bean
    public ServletListenerRegistrationBean<HttpSessionEventPublisher> publicadorEventosSesion() {
        return new ServletListenerRegistrationBean<>(new HttpSessionEventPublisher());
    }

    @Bean
    public SessionAuthenticationStrategy estrategiaSesion(SessionRegistry registroSesiones, CookieCsrfTokenRepository repositorioCsrf) {
        return new CompositeSessionAuthenticationStrategy(List.of(
                new ChangeSessionIdAuthenticationStrategy(),
                new CsrfAuthenticationStrategy(repositorioCsrf),
                new RegisterSessionAuthenticationStrategy(registroSesiones)));
    }

    @Bean
    public CookieCsrfTokenRepository repositorioCsrf() {
        var repositorio = CookieCsrfTokenRepository.withHttpOnlyFalse();
        repositorio.setCookiePath("/");
        return repositorio;
    }

    @Bean
    public SecurityContextRepository repositorioContexto() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public AuthenticationManager gestorAutenticacion(UsuarioDetailsService usuarioDetailsService,
            PasswordEncoder codificadorClave) {
        DaoAuthenticationProvider proveedor = new DaoAuthenticationProvider(usuarioDetailsService);
        proveedor.setPasswordEncoder(codificadorClave);
        return new ProviderManager(proveedor);
    }

    @Bean
    public CorsConfigurationSource fuenteCors() {
        CorsConfiguration configuracion = new CorsConfiguration();
        configuracion.setAllowedOrigins(pe.edu.restaurante.backend_restaurante.services.RedLocalService.origenesFrontend());
        configuracion.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuracion.setAllowedHeaders(List.of("Content-Type", "Accept", "X-XSRF-TOKEN", "X-Requested-With", "Idempotency-Key"));
        configuracion.setAllowCredentials(true);
        configuracion.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource fuente = new UrlBasedCorsConfigurationSource();
        fuente.registerCorsConfiguration("/**", configuracion);
        return fuente;
    }

}

