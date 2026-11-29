package br.com.pizzariarhino.printer.config;

import br.com.pizzariarhino.printer.config.secret.SecretProtector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Guarda a chave da impressora ({@code rhp_...}) criptografada em disco.
 * No Windows usa o DPAPI (só o mesmo usuário do Windows consegue abrir). A chave nunca vai para log.
 */
public class SecretStore {

    private static final Logger log = LoggerFactory.getLogger(SecretStore.class);

    private final Path file;
    private final SecretProtector protector;
    private volatile String cached;

    public SecretStore(Path file, SecretProtector protector) {
        this.file = file;
        this.protector = protector;
    }

    /** A chave salva, se houver. */
    public synchronized Optional<String> key() {
        if (cached == null && Files.exists(file)) {
            try {
                cached = new String(protector.unprotect(Files.readAllBytes(file)), StandardCharsets.UTF_8);
            } catch (Exception e) {
                log.warn("Não foi possível abrir a chave salva (outro usuário do Windows?)");
                return Optional.empty();
            }
        }
        return Optional.ofNullable(cached).filter(k -> !k.isBlank());
    }

    /** Grava uma chave nova (substitui a anterior). */
    public synchronized void save(String key) throws IOException {
        String clean = key.trim();
        try {
            Files.write(file, protector.protect(clean.getBytes(StandardCharsets.UTF_8)));
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("Não foi possível criptografar a chave", e);
        }
        cached = clean;
    }

    /** Apaga a chave. */
    public synchronized void clear() throws IOException {
        Files.deleteIfExists(file);
        cached = null;
    }

    /** Versão para mostrar na tela: só o começo ({@code rhp_abc…}). */
    public Optional<String> masked() {
        return key().map(SecretStore::mask);
    }

    /** {@code rhp_abcdef123} → {@code rhp_abc…}. */
    public static String mask(String key) {
        return key.length() <= 7 ? "rhp_…" : key.substring(0, 7) + "…";
    }
}
