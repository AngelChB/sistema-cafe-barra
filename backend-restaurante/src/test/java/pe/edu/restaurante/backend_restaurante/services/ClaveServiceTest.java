package pe.edu.restaurante.backend_restaurante.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ClaveServiceTest {

    private final ClaveService claveService = new ClaveService();

    private String construirHash(int iteraciones, int longitudSal, int longitudHash) {
        return "PBKDF2$" + iteraciones + "$"
                + Base64.getEncoder().encodeToString(new byte[longitudSal]) + "$"
                + Base64.getEncoder().encodeToString(new byte[longitudHash]);
    }

    @Test
    @DisplayName("generarHash produce el formato PBKDF2$iteraciones$sal$hash con longitudes correctas")
    void formatoGeneradoEsCorrecto() {
        String hash = claveService.generarHash("ClaveSegura123");

        String[] partes = hash.split("\\$");
        assertEquals(4, partes.length);
        assertEquals("PBKDF2", partes[0]);
        assertEquals("120000", partes[1]);
        assertEquals(83, hash.length(), "El hash generado debe tener 83 caracteres como el formato existente");
        assertEquals(24, partes[2].length(), "Base64 de 16 bytes de sal");
        assertEquals(44, partes[3].length(), "Base64 de 32 bytes de hash");
    }

    @Test
    @DisplayName("dos hashes de la misma clave usan sales distintas y ambos se verifican")
    void salesDistintasYVerificacion() {
        String hash1 = claveService.generarHash("ClaveSegura123");
        String hash2 = claveService.generarHash("ClaveSegura123");

        assertNotEquals(hash1, hash2);
        assertTrue(claveService.verificar("ClaveSegura123", hash1));
        assertTrue(claveService.verificar("ClaveSegura123", hash2));
    }

    @Test
    @DisplayName("verificar acepta la clave correcta y rechaza la incorrecta")
    void verificarClave() {
        String hash = claveService.generarHash("Mi-Contraseña-2026");

        assertTrue(claveService.verificar("Mi-Contraseña-2026", hash));
        assertFalse(claveService.verificar("otra-clave", hash));
        assertFalse(claveService.verificar("Mi-Contraseña-2027", hash));
    }

    @Test
    @DisplayName("rechaza formatos inválidos")
    void formatosInvalidos() {
        String valido = claveService.generarHash("x-Clave-1");

        assertFalse(claveService.verificar("x-Clave-1", "sin-formato"));
        assertFalse(claveService.verificar("x-Clave-1", "PBKDF2$120000$solo-tres-partes"));
        assertFalse(claveService.verificar("x-Clave-1", "SCRYPT$120000$" + valido.split("\\$")[2] + "$" + valido.split("\\$")[3]));
        assertFalse(claveService.verificar("x-Clave-1", "PBKDF2$no-es-numero$sal$hash"));
    }

    @Test
    @DisplayName("rechaza iteraciones fuera del rango permitido")
    void iteracionesFueraDeRango() {
        assertFalse(claveService.verificar("c", construirHash(99999, 16, 32)));
        assertFalse(claveService.verificar("c", construirHash(1000001, 16, 32)));
    }

    @Test
    @DisplayName("acepta el límite inferior del rango de iteraciones cuando la clave corresponde")
    void iteracionesLimiteInferiorValido() {
        byte[] sal = new byte[16];
        new SecureRandom().nextBytes(sal);
        PBEKeySpec especificacion = new PBEKeySpec("clave-a-100k".toCharArray(), sal, 100000, 256);
        try {
            byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(especificacion).getEncoded();
            String hashLimite = "PBKDF2$100000$"
                    + Base64.getEncoder().encodeToString(sal) + "$"
                    + Base64.getEncoder().encodeToString(hash);
            assertTrue(claveService.verificar("clave-a-100k", hashLimite));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        } finally {
            especificacion.clearPassword();
        }
    }

    @Test
    @DisplayName("rechaza sal o hash de longitud incorrecta")
    void longitudesInvalidas() {
        assertFalse(claveService.verificar("c", construirHash(120000, 15, 32)));
        assertFalse(claveService.verificar("c", construirHash(120000, 16, 31)));
        assertFalse(claveService.verificar("c", construirHash(120000, 16, 33)));
    }

    @Test
    @DisplayName("rechaza el formato hexadecimal antiguo de 64 caracteres")
    void hexLegadoRechazado() {
        String hexLegado = "a1b2c3d4e5f6a7b8a1b2c3d4e5f6a7b8a1b2c3d4e5f6a7b8a1b2c3d4e5f6a7b8";
        assertEquals(64, hexLegado.length());
        assertFalse(claveService.verificar(hexLegado, hexLegado));
    }

    @Test
    @DisplayName("rechaza Base64 inválido y entradas nulas o vacías")
    void entradaCorrupta() {
        assertFalse(claveService.verificar("c", "PBKDF2$120000$!!!###$$$@@@$$$%%%&"));
        assertFalse(claveService.verificar(null, "PBKDF2$120000$" + claveService.generarHash("c").split("\\$")[2]));
        assertFalse(claveService.verificar("", "PBKDF2$120000$s$hash"));
        assertFalse(claveService.verificar("c", null));
        assertFalse(claveService.verificar("c", "  "));
    }

    @Test
    @DisplayName("generarHash rechaza clave nula o vacía")
    void generarHashRechazaEntradaInvalida() {
        assertThrows(IllegalArgumentException.class, () -> claveService.generarHash(null));
        assertThrows(IllegalArgumentException.class, () -> claveService.generarHash("  "));
    }

}
