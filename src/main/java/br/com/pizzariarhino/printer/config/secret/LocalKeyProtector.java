package br.com.pizzariarhino.printer.config.secret;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.SecureRandom;

/**
 * Fora do Windows (desenvolvimento): AES-GCM com uma chave aleatória guardada ao lado, só legível pelo usuário.
 * Não substitui o DPAPI; serve para a chave não ficar em texto puro no disco.
 */
public class LocalKeyProtector implements SecretProtector {

    private static final SecureRandom RANDOM = new SecureRandom();
    private final Path keyFile;

    public LocalKeyProtector(Path keyFile) {
        this.keyFile = keyFile;
    }

    private SecretKeySpec key() throws Exception {
        if (!Files.exists(keyFile)) {
            byte[] k = new byte[32];
            RANDOM.nextBytes(k);
            Files.write(keyFile, k);
            try {
                Files.setPosixFilePermissions(keyFile, PosixFilePermissions.fromString("rw-------"));
            } catch (UnsupportedOperationException ignored) {
                // sistema sem permissões POSIX
            }
        }
        return new SecretKeySpec(Files.readAllBytes(keyFile), "AES");
    }

    @Override
    public byte[] protect(byte[] plain) throws Exception {
        byte[] iv = new byte[12];
        RANDOM.nextBytes(iv);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(128, iv));
        byte[] enc = c.doFinal(plain);
        return ByteBuffer.allocate(iv.length + enc.length).put(iv).put(enc).array();
    }

    @Override
    public byte[] unprotect(byte[] data) throws Exception {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, data, 0, 12));
        return c.doFinal(data, 12, data.length - 12);
    }
}
