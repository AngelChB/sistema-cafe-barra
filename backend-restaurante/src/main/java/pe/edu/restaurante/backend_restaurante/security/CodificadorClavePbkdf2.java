package pe.edu.restaurante.backend_restaurante.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import pe.edu.restaurante.backend_restaurante.services.ClaveService;

@Component
public class CodificadorClavePbkdf2 implements PasswordEncoder {

    @Autowired
    private ClaveService claveService;

    @Override
    public String encode(CharSequence clave) {
        return claveService.generarHash(clave == null ? "" : clave.toString());
    }

    @Override
    public boolean matches(CharSequence clave, String hashGuardado) {
        return claveService.verificar(clave == null ? "" : clave.toString(), hashGuardado);
    }

}
