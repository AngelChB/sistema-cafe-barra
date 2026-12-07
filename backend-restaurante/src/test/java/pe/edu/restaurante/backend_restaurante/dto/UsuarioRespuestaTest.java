package pe.edu.restaurante.backend_restaurante.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import pe.edu.restaurante.backend_restaurante.models.RolModel;
import pe.edu.restaurante.backend_restaurante.models.UsuarioModel;

class UsuarioRespuestaTest {

    private UsuarioModel entidad() {
        RolModel rol = new RolModel();
        rol.setIdrol(1);
        rol.setNombre("Administrador");

        UsuarioModel usuario = new UsuarioModel();
        usuario.setIdusuario(7);
        usuario.setNombre("Admin Principal");
        usuario.setLogin("admin");
        usuario.setClave("PBKDF2$120000$valor-de-prueba");
        usuario.setRoles(java.util.Set.of(rol));
        return usuario;
    }

    @Test
    @DisplayName("desde: copia idusuario, nombre, usuario, roles")
    void mapeoCompleto() {
        UsuarioRespuesta respuesta = UsuarioRespuesta.desde(entidad());

        assertEquals(7, respuesta.idusuario());
        assertEquals("Admin Principal", respuesta.nombre());
        assertEquals("admin", respuesta.usuario());
        assertEquals(1, respuesta.rol().idrol());
        assertEquals("Administrador", respuesta.rol().nombre());
    }

    @Test
    @DisplayName("el record nunca contiene la contraseña ni su hash")
    void sinClaveEnElRecord() {
        List<String> campos = Arrays.stream(UsuarioRespuesta.class.getRecordComponents())
                .map(RecordComponent::getName)
                .toList();

        assertTrue(campos.containsAll(List.of("idusuario", "nombre", "login", "roles")),
                "El DTO debe exponer idusuario, nombre, usuario, roles.");
        assertTrue(campos.stream().noneMatch(nombre -> nombre.toLowerCase().contains("clave")
                || nombre.toLowerCase().contains("password")),
                "El DTO no debe tener componentes de contraseña.");
    }

    @Test
    @DisplayName("el record y su rol embebido no exponen accesores de clave")
    void sinMetodosDeClave() {
        List<String> prohibidos = List.of("getClave", "clave", "password");
        List<Method> metodos = new java.util.ArrayList<>();
        metodos.addAll(Arrays.asList(UsuarioRespuesta.class.getDeclaredMethods()));
        metodos.addAll(Arrays.asList(UsuarioRespuesta.RolRespuesta.class.getDeclaredMethods()));

        assertTrue(metodos.stream()
                .noneMatch(metodo -> prohibidos.contains(metodo.getName().toLowerCase())),
                "Ningún método del DTO debe exponer la clave.");
    }

    @Test
    @DisplayName("RolRespuesta: solo idrol y nombre, sin campos adicionales")
    void rolRespuestaMinimo() {
        List<String> campos = Arrays.stream(UsuarioRespuesta.RolRespuesta.class.getRecordComponents())
                .map(RecordComponent::getName)
                .toList();

        assertEquals(List.of("idrol", "nombre"), campos);
    }

}
