package pe.edu.restaurante.backend_restaurante.config;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pe.edu.restaurante.backend_restaurante.repositories.IEstadoPedidoRepository;
import pe.edu.restaurante.backend_restaurante.repositories.ICajaControlRepository;
import pe.edu.restaurante.backend_restaurante.models.EstadoPedidoModel;
import pe.edu.restaurante.backend_restaurante.models.CajaControlModel;

@Configuration
public class EstadoEnvioConfig {
    @Bean
    ApplicationRunner asegurarEstadoEnCamino(IEstadoPedidoRepository estados, ICajaControlRepository control) {
        return args -> {
            if(estados.findByNombreIgnoreCase("EN_CAMINO").isEmpty()) {
                var m=new EstadoPedidoModel();m.setNombre("EN_CAMINO");m.setGlosa("Pedido enviado de cocina hacia la mesa");estados.saveAndFlush(m);
            }
            if(!control.existsById(1)) {var m=new CajaControlModel();m.setId(1);control.saveAndFlush(m);}
        };
    }
}
