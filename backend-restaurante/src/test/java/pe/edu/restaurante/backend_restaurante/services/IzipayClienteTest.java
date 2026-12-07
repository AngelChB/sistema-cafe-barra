package pe.edu.restaurante.backend_restaurante.services;

import static org.junit.jupiter.api.Assertions.*;
import java.net.*;
import java.net.http.HttpClient;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import pe.edu.restaurante.backend_restaurante.config.IzipayConfig;
import pe.edu.restaurante.backend_restaurante.repositories.IzipayIntentoRepository.Intento;
import tools.jackson.databind.json.JsonMapper;

class IzipayClienteTest {
    @Test void tokenYConsultaSiguenContratoOficialSinDatosDeTarjeta() throws Exception {
        var json=JsonMapper.builder().build();var llamadas=new AtomicInteger();
        var correlaciones=new java.util.concurrent.CopyOnWriteArrayList<String>();
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/security/v1/Token/Generate", e->{
            llamadas.incrementAndGet();var body=json.readTree(new String(e.getRequestBody().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8));
            assertEquals("ECOMMERCE",body.path("requestSource").asString());assertEquals("25.00",body.path("amount").asString());
            assertEquals("test-api-key-at-least-16",body.path("publicKey").asString());assertFalse(body.has("card"));
            String correlacion=e.getRequestHeaders().getFirst("transactionId");
            assertFalse(correlaciones.contains(correlacion),"No reutilizar transactionId al generar otro token");
            correlaciones.add(correlacion);
            byte[] b="{\"code\":\"00\",\"response\":{\"token\":\"session-test\"}}".getBytes();e.sendResponseHeaders(200,b.length);e.getResponseBody().write(b);e.close();
        });
        server.createContext("/orderinfo/v1/Transaction/Search",e->{
            llamadas.incrementAndGet();assertEquals("Bearer session-test",e.getRequestHeaders().getFirst("Authorization"));
            assertEquals(correlaciones.getLast(),e.getRequestHeaders().getFirst("transactionId"));
            assertNotEquals("transaction123",e.getRequestHeaders().getFirst("transactionId"));
            var body=json.readTree(new String(e.getRequestBody().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8));
            assertEquals("ORDER12345",body.path("numberOrden").asString());
            byte[] b="{\"code\":\"00\",\"response\":{}}".getBytes();e.sendResponseHeaders(200,b.length);e.getResponseBody().write(b);e.close();
        });
        server.start();
        try {
            var config=new IzipayConfig(true,true,"1234567","test-api-key-at-least-16","hash-test","public-rsa-test","");
            var cliente=new IzipayCliente(config,HttpClient.newHttpClient(),URI.create("http://127.0.0.1:"+server.getAddress().getPort()));
            var i=new Intento("id",10,"transaction123","ORDER12345",new BigDecimal("25.00"),"PENDIENTE",config.comercio,true,null,null,null,LocalDateTime.now());
            assertEquals("session-test",cliente.token(i));cliente.consultar(i);cliente.consultar(i);assertEquals(5,llamadas.get());
            assertEquals("transaction123",correlaciones.getFirst());assertEquals(3,correlaciones.size());
        } finally {server.stop(0);}
    }
    @Test void rechazoDeSesionMuestraLaCausaSinExponerCredenciales() throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/security/v1/Token/Generate",e->{
            e.getRequestBody().readAllBytes();byte[] body="{\"code\":\"400\",\"message\":\"Estructura invalida\"}".getBytes();
            e.sendResponseHeaders(400,body.length);e.getResponseBody().write(body);e.close();
        });server.start();
        try {
            var config=new IzipayConfig(true,true,"1234567","test-api-key-at-least-16","hash-test","public-rsa-test","");
            var cliente=new IzipayCliente(config,HttpClient.newHttpClient(),URI.create("http://127.0.0.1:"+server.getAddress().getPort()));
            var i=new Intento("id",10,"transaction123","ORDER12345",new BigDecimal("25.00"),"CREANDO",config.comercio,true,null,null,null,LocalDateTime.now());
            var error=assertThrows(org.springframework.web.server.ResponseStatusException.class,()->cliente.token(i));
            assertEquals(502,error.getStatusCode().value());assertTrue(error.getReason().contains("sesión de pago (HTTP 400)"));
            assertFalse(error.getReason().contains(config.apiKey));
            var respuesta=new pe.edu.restaurante.backend_restaurante.controllers.ApiExceptionHandler().estadoHttp(error);
            assertEquals(error.getReason(),respuesta.getBody().get("mensaje"));
        } finally {server.stop(0);}
    }

    @Test void soloLaConsultaDemoReconoceHttp403McSinIgnorarOtrosErrores() throws Exception {
        var codigo=new java.util.concurrent.atomic.AtomicReference<String>("MC");
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/security/v1/Token/Generate",e->{
            e.getRequestBody().readAllBytes();byte[] body="{\"code\":\"00\",\"response\":{\"token\":\"session-test\"}}".getBytes();
            e.sendResponseHeaders(200,body.length);e.getResponseBody().write(body);e.close();
        });
        server.createContext("/orderinfo/v1/Transaction/Search",e->{
            e.getRequestBody().readAllBytes();byte[] body=("{\"code\":\""+codigo.get()+"\"}").getBytes();
            e.sendResponseHeaders(403,body.length);e.getResponseBody().write(body);e.close();
        });server.start();
        try {
            var config=new IzipayConfig(true,true,"","","","","",true);
            var i=new Intento("id",10,"transaction123","ORDER12345",new BigDecimal("25.00"),"PENDIENTE",config.comercio,true,null,null,null,LocalDateTime.now());
            var base=URI.create("http://127.0.0.1:"+server.getAddress().getPort());
            var cliente=new IzipayCliente(config,HttpClient.newHttpClient(),base);
            assertEquals("MC",cliente.consultar(i).path("code").asString());
            codigo.set("401");assertThrows(org.springframework.web.server.ResponseStatusException.class,()->cliente.consultar(i));
            codigo.set("MC");
            var propio=new IzipayConfig(true,true,config.comercio,"test-api-key-at-least-16","hash","rsa","");
            var clientePropio=new IzipayCliente(propio,HttpClient.newHttpClient(),base);
            assertThrows(org.springframework.web.server.ResponseStatusException.class,()->clientePropio.consultar(i));
        } finally {server.stop(0);}
    }

}
