package br.com.pizzariarhino.printer.config.secret;

import com.sun.jna.platform.win32.Crypt32Util;

/**
 * Windows DPAPI ({@code CryptProtectData}): o arquivo só abre no mesmo usuário do Windows.
 */
public class DpapiProtector implements SecretProtector {

    private static final byte[] ENTROPY = "RhinoPrinter/printer-key".getBytes();

    @Override
    public byte[] protect(byte[] plain) {
        return Crypt32Util.cryptProtectData(plain, ENTROPY, 0, "Rhino Printer", null);
    }

    @Override
    public byte[] unprotect(byte[] protectedData) {
        return Crypt32Util.cryptUnprotectData(protectedData, ENTROPY, 0, null);
    }
}
