package br.com.pizzariarhino.printer.config.secret;

/** Criptografa e descriptografa pequenos segredos (a chave da impressora). */
public interface SecretProtector {

    byte[] protect(byte[] plain) throws Exception;

    byte[] unprotect(byte[] protectedData) throws Exception;

    /** DPAPI no Windows; fora dele, uma proteção local só para desenvolvimento. */
    static SecretProtector forCurrentOs(java.nio.file.Path dataDir) {
        if (System.getProperty("os.name", "").toLowerCase().contains("win")) {
            return new DpapiProtector();
        }
        return new LocalKeyProtector(dataDir.resolve(".local-key"));
    }
}
