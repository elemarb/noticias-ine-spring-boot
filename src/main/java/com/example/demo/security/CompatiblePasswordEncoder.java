package com.example.demo.security;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

/**
 * PasswordEncoder COMPATIBLE con el historial de la tabla 'admin' (Clase 09).
 *
 * La tabla mezcla formatos segun la epoca del sitio PHP:
 * 1. bcrypt ($2a$/$2b$/$2y$...)     -> delega en BCryptPasswordEncoder
 *    (los usuarios que crea este proyecto usan este formato; PHP genera $2y$
 *    y Spring lo acepta).
 * 2. Legado: 44 caracteres base64   -> se recalcula base64(SHA-256(clave))
 *    y se compara en igualdad exacta (es el formato observado en la BD:
 *    "c1ox1n5SVosT8TQ+llL2bhZWehopwhpbmzZneOiSyhw=").
 * 3. Fallback texto claro           -> comparacion directa (solo cuentas viejas
 *    sin hash; se recomienda migrarlas).
 *
 * encode() siempre produce bcrypt: cualquier clave nueva que se guarde desde
 * aca queda en el formato moderno.
 */
public class CompatiblePasswordEncoder implements PasswordEncoder {

    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();

    @Override
    public String encode(CharSequence claveCruda) {
        return bcrypt.encode(claveCruda);
    }

    @Override
    public boolean matches(CharSequence claveCruda, String almacenada) {
        if (almacenada == null || almacenada.isEmpty() || claveCruda == null) {
            return false;
        }

        // Soportar el prefijo de DelegatingPasswordEncoder si alguien lo usa ({bcrypt}...)
        if (almacenada.startsWith("{bcrypt}")) {
            return bcrypt.matches(claveCruda, almacenada.substring(8));
        }

        // 1. Bcrypt
        if (almacenada.startsWith("$2a$") || almacenada.startsWith("$2b$") || almacenada.startsWith("$2y$")) {
            return bcrypt.matches(claveCruda, almacenada);
        }

        // 2. Legado INE: base64 estandar de 44 caracteres (hash SHA-256 binario)
        if (almacenada.matches("^[A-Za-z0-9+/]{43}=$")) {
            return base64Sha256(claveCruda.toString()).equals(almacenada);
        }

        // 3. Texto claro (cuentas historicas sin hash)
        return almacenada.equals(claveCruda.toString());
    }

    /** base64_encode(hash('sha256', $pass, true)) equivalente en PHP */
    public static String base64Sha256(String texto) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            byte[] hash = sha256.digest(texto.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible en la JVM", e);
        }
    }
}
