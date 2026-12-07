package pe.edu.restaurante.backend_restaurante.controllers;

import java.util.ArrayList;
import java.util.NoSuchElementException;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.CacheControl;
import pe.edu.restaurante.backend_restaurante.dto.ConsultaDni;
import pe.edu.restaurante.backend_restaurante.dto.ResultadoDni;
import pe.edu.restaurante.backend_restaurante.services.DniService;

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

import pe.edu.restaurante.backend_restaurante.models.ClienteModel;
import pe.edu.restaurante.backend_restaurante.services.ClienteService;

@RestController
@RequestMapping("/clientes")
public class ClienteController {

    @Autowired
    private ClienteService clienteService;

    @Autowired
    private DniService dniService;

    @PostMapping("/consulta-dni")
    public ResponseEntity<ResultadoDni> consultarDni(
            @RequestBody ConsultaDni solicitud,
            HttpSession sesion) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(dniService.consultar(solicitud.dni(), sesion));
    }

    @GetMapping
    public ArrayList<ClienteModel> listarTodos() {
        return clienteService.listarClientes();
    }

    @GetMapping("/{idcliente}")
    public ResponseEntity<ClienteModel> buscarPorId(@PathVariable Integer idcliente) {
        ClienteModel cliente = clienteService.listarClientePorId(idcliente)
                .orElseThrow(() -> new NoSuchElementException("Cliente no encontrado."));

        return ResponseEntity.ok(cliente);
    }

    @GetMapping("/dni/{dni}")
    public ResponseEntity<ClienteModel> buscarPorDni(@PathVariable String dni) {
        ClienteModel cliente = clienteService.buscarClientePorDni(dni)
                .orElseThrow(() -> new NoSuchElementException("Cliente no encontrado."));

        return ResponseEntity.ok(cliente);
    }

    @PostMapping
    public ResponseEntity<ClienteModel> nuevo(@RequestBody ClienteModel cliente) {
        return ResponseEntity.status(HttpStatus.CREATED).body(clienteService.nuevoCliente(cliente));
    }

    @PutMapping("/{idcliente}")
    public ResponseEntity<ClienteModel> actualizar(
            @PathVariable Integer idcliente,
            @RequestBody ClienteModel datos) {

        return ResponseEntity.ok(clienteService.actualizarCliente(idcliente, datos));
    }

    @DeleteMapping("/{idcliente}")
    public ResponseEntity<Void> eliminar(@PathVariable Integer idcliente) {
        clienteService.eliminarCliente(idcliente);
        return ResponseEntity.noContent().build();
    }

}
