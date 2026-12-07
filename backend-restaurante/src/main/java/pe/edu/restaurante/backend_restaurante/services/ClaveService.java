package pe.edu.restaurante.backend_restaurante.services;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

import org.springframework.stereotype.Service;

@Service
public class ClaveService {

    private static final String PREFIJO = "PBKDF2";
    private static final String ALGORITMO = "PBKDF2WithHmacSHA256";

    private static final int ITERACIONES = 120000;
    private static final int ITERACIONES_MINIMAS = 100000;
    private static final int ITERACIONES_MAXIMAS = 1000000;

    private static final int LONGITUD_CLAVE_BITS = 256;
    private static final int LONGITUD_CLAVE_BYTES = LONGITUD_CLAVE_BITS / 8;
    private static final int LONGITUD_SAL_BYTES = 16;

    private final SecureRandom secureRandom = new SecureRandom();

    public String generarHash(String clave) {
        if (clave == null || clave.isBlank()) {
            throw new IllegalArgumentException("La contraseña es obligatoria.");
        }

        byte[] sal = new byte[LONGITUD_SAL_BYTES];
        secureRandom.nextBytes(sal);

        byte[] hash = iterar(clave.toCharArray(), sal, ITERACIONES);

        return PREFIJO + "$" + ITERACIONES + "$"
                + Base64.getEncoder().encodeToString(sal) + "$"
                + Base64.getEncoder().encodeToString(hash);
    }

    public boolean verificar(String clave, String hashGuardado) {
        if (clave == null || clave.isBlank() || hashGuardado == null || hashGuardado.isBlank()) {
            return false;
        }

        String[] partes = hashGuardado.split("\\$");
        if (partes.length != 4 || !PREFIJO.equals(partes[0])) {
            return false;
        }

        int iteraciones;
        try {
            iteraciones = Integer.parseInt(partes[1]);
        } catch (NumberFormatException ex) {
            return false;
        }
        if (iteraciones < ITERACIONES_MINIMAS || iteraciones > ITERACIONES_MAXIMAS) {
            return false;
        }

        byte[] sal;
        byte[] hashEsperado;
        try {
            sal = Base64.getDecoder().decode(partes[2]);
            hashEsperado = Base64.getDecoder().decode(partes[3]);
        } catch (IllegalArgumentException ex) {
            return false;
        }
        if (sal.length != LONGITUD_SAL_BYTES || hashEsperado.length != LONGITUD_CLAVE_BYTES) {
            return false;
        }

        byte[] hashCalculado = iterar(clave.toCharArray(), sal, iteraciones);
        return MessageDigest.isEqual(hashCalculado, hashEsperado);
    }

    private byte[] iterar(char[] clave, byte[] sal, int iteraciones) {
        PBEKeySpec especificacion = new PBEKeySpec(clave, sal, iteraciones, LONGITUD_CLAVE_BITS);
        try {
            return SecretKeyFactory.getInstance(ALGORITMO).generateSecret(especificacion).getEncoded();
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("No se pudo procesar la contraseña.");
        } finally {
            especificacion.clearPassword();
        }
    }

}
