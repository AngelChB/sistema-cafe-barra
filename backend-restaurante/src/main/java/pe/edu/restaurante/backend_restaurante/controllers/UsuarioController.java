package pe.edu.restaurante.backend_restaurante.controllers;

import java.util.ArrayList;
import java.util.NoSuchElementException;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import pe.edu.restaurante.backend_restaurante.dto.UsuarioClave;
import pe.edu.restaurante.backend_restaurante.dto.UsuarioRespuesta;
import pe.edu.restaurante.backend_restaurante.dto.UsuarioEdicion;
import pe.edu.restaurante.backend_restaurante.dto.UsuarioNuevo;
import pe.edu.restaurante.backend_restaurante.services.UsuarioService;

@RestController
@RequestMapping("/usuarios")
public class UsuarioController {

    @Autowired
    private UsuarioService usuarioService;

    @GetMapping
    public ArrayList<UsuarioRespuesta> listarTodos() {
        return usuarioService.listarRespuestas();
    }

    @GetMapping("/{idusuario}")
    public ResponseEntity<UsuarioRespuesta> buscarPorId(@PathVariable Integer idusuario) {
        UsuarioRespuesta usuario = usuarioService.listarRespuestaPorId(idusuario)
                .orElseThrow(() -> new NoSuchElementException("Usuario no encontrado."));

        return ResponseEntity.ok(usuario);
    }

    @PostMapping
    public ResponseEntity<UsuarioRespuesta> nuevo(@RequestBody UsuarioNuevo datos) {
        return ResponseEntity.status(HttpStatus.CREATED).body(usuarioService.registrarUsuario(datos));
    }

    @PutMapping("/{idusuario}")
    public ResponseEntity<UsuarioRespuesta> actualizar(
            @PathVariable Integer idusuario,
            @RequestBody UsuarioEdicion datos) {

        return ResponseEntity.ok(usuarioService.actualizarUsuario(idusuario, datos));
    }

    @PutMapping("/{idusuario}/clave")
    public ResponseEntity<UsuarioRespuesta> restablecerClave(
            @PathVariable Integer idusuario,
            @RequestBody UsuarioClave datos) {

        return ResponseEntity.ok(usuarioService.restablecerClave(idusuario, datos));
    }

    @DeleteMapping("/{idusuario}")
    public ResponseEntity<Void> eliminar(@PathVariable Integer idusuario) {
        usuarioService.eliminarUsuario(idusuario);
        return ResponseEntity.noContent().build();
    }

}
