package pe.edu.restaurante.backend_restaurante.services;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Proxy;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import pe.edu.restaurante.backend_restaurante.models.ClienteModel;
import pe.edu.restaurante.backend_restaurante.repositories.IClienteRepository;
import tools.jackson.databind.json.JsonMapper;

class DniServiceTest {
    private HttpServer servidor;
    private URI endpoint;
    private final AtomicInteger llamadas = new AtomicInteger();
    private int estado;
    private String respuesta;
    private String cabecera;
    private String cuerpo;
    private ClienteModel existente;

    @BeforeEach
    void preparar() throws Exception {
        estado = 200;
        respuesta = """
            {"success":true,"data":{"numero":"12345678","nombres":"ANA MARIA",
            "apellido_paterno":"PRUEBA","apellido_materno":"EJEMPLO"}}
            """;
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/dni", intercambio -> {
            llamadas.incrementAndGet();
            cabecera = intercambio.getRequestHeaders().getFirst("Authorization");
            cuerpo = new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            byte[] contenido = respuesta.getBytes(StandardCharsets.UTF_8);
            intercambio.sendResponseHeaders(estado, contenido.length);
            intercambio.getResponseBody().write(contenido);
            intercambio.close();
        });
        servidor.start();
        endpoint = URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/dni");
    }

    @AfterEach void cerrar() { servidor.stop(0); }

    private DniService servicio(String token) {
        var repositorio = (IClienteRepository) Proxy.newProxyInstance(IClienteRepository.class.getClassLoader(),
                new Class<?>[] { IClienteRepository.class }, (obj, metodo, args) -> {
                    assertEquals("findByDni", metodo.getName(), "Consultar nunca escribe clientes");
                    return Optional.ofNullable(existente);
                });
        return new DniService(repositorio, token, endpoint);
    }

    @Test void dniInvalidoNoConsultaNada() {
        assertThrows(IllegalArgumentException.class,
                () -> servicio("prueba").consultar("1234x678", new MockHttpSession()));
        assertEquals(0, llamadas.get());
    }

    @Test void clienteLocalNoConsumeApi() {
        existente = new ClienteModel();
        existente.setIdcliente(7); existente.setNombre("CLIENTE LOCAL"); existente.setTelefono("999999999");
        var resultado = servicio("prueba").consultar("12345678", new MockHttpSession());
        assertEquals(7, resultado.idcliente());
        assertEquals("CLIENTE LOCAL", resultado.nombre());
        assertEquals(0, llamadas.get());
    }

    @Test void sinTokenPermiteRegistroManual() {
        var resultado = servicio("").consultar("12345678", new MockHttpSession());
        assertNull(resultado.nombre());
        assertTrue(resultado.mensaje().contains("manualmente"));
        assertEquals(0, llamadas.get());
    }

    @Test void consultaContratoRealYReutilizaRespuestaTemporal() {
        var servicio = servicio("token-de-prueba");
        var resultado = servicio.consultar("12345678", new MockHttpSession());
        assertEquals("ANA MARIA PRUEBA EJEMPLO", resultado.nombre());
        assertNull(resultado.idcliente());
        assertEquals("Bearer token-de-prueba", cabecera);
        assertTrue(cuerpo.contains("12345678"));
        assertEquals(resultado, servicio.consultar("12345678", new MockHttpSession()));
        assertEquals(1, llamadas.get());
    }

    @Test void noDevuelveDatosDeOtroDni() {
        respuesta = respuesta.replace("12345678", "87654321");
        assertNull(servicio("prueba").consultar("12345678", new MockHttpSession()).nombre());
    }

    @Test void cuotaAgotadaOTokenRechazadoNoBloqueanElNombreManual() {
        for (int codigo : new int[] { 401, 403, 404, 429, 500 }) {
            estado = codigo;
            var resultado = servicio("prueba").consultar("12345678", new MockHttpSession());
            assertNull(resultado.nombre());
            assertTrue(resultado.mensaje().contains("manualmente"));
        }
    }

    @Test void respuestaInvalidaNoFiltraContenidoDelProveedor() {
        respuesta = "respuesta privada inválida";
        var resultado = servicio("prueba").consultar("12345678", new MockHttpSession());
        assertNull(resultado.nombre());
        assertFalse(resultado.mensaje().contains("privada"));
    }

    @Test void nombreLargoNoSeTruncaSilenciosamente() {
        respuesta = respuesta.replace("ANA MARIA", "UN NOMBRE DE PRUEBA MUY LARGO PARA VERIFICAR EL LIMITE");
        var resultado = servicio("prueba").consultar("12345678", new MockHttpSession());
        assertTrue(resultado.nombre().length() > 45);
        assertTrue(resultado.mensaje().contains("45"));
    }

    @Test void limitaConsultasPorSesion() {
        var servicio = servicio("prueba");
        var sesion = new MockHttpSession();
        for (int i = 0; i < 6; i++) servicio.consultar("12345678", sesion);
        assertNull(servicio.consultar("12345678", sesion).nombre());
        assertNotNull(servicio.consultar("12345678", new MockHttpSession()).nombre());
    }

    @Test void cartaPublicaSoloEntregaNombreDniYMensaje() {
        existente = new ClienteModel();
        existente.setIdcliente(7); existente.setNombre("CLIENTE LOCAL"); existente.setTelefono("999999999");
        String publico = JsonMapper.builder().build().writeValueAsString(
                servicio("prueba").consultar("12345678", new MockHttpSession()).publico());
        assertTrue(publico.contains("CLIENTE LOCAL"));
        assertFalse(publico.contains("idcliente"));
        assertFalse(publico.contains("telefono"));
        assertFalse(publico.contains("999999999"));
    }
}
