package br.com.pizzariarhino.printer.printing.transports;

import br.com.pizzariarhino.printer.printing.PrintDocument;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;

/**
 * Impressora de rede: abre um socket TCP (porta 9100 por padrão) e escreve os bytes.
 * Antes, pergunta o estado do papel ({@code DLE EOT 4}); se a impressora não responder, segue normalmente.
 */
public class NetworkTransport implements PrintTransport {

    private static final int CONNECT_TIMEOUT_MS = 5000;
    private static final int STATUS_TIMEOUT_MS = 1500;

    private final String host;
    private final int port;

    public NetworkTransport(String host, int port) {
        this.host = host;
        this.port = port <= 0 ? 9100 : port;
    }

    @Override
    public void send(PrintDocument doc) throws PrintFailedException {
        if (host == null || host.isBlank()) throw new PrintFailedException("IP da impressora de rede não informado");
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host.trim(), port), CONNECT_TIMEOUT_MS);
            socket.setSoTimeout(STATUS_TIMEOUT_MS);
            OutputStream out = socket.getOutputStream();
            checkPaper(out, socket.getInputStream());
            out.write(doc.bytes());
            out.flush();
            socket.shutdownOutput();
        } catch (UnknownHostException e) {
            throw new PrintFailedException("Endereço da impressora de rede inválido", e);
        } catch (ConnectException | SocketTimeoutException e) {
            throw new PrintFailedException("Impressora de rede não responde (" + host + ":" + port + ")", e);
        } catch (IOException e) {
            throw new PrintFailedException("Erro de comunicação com a impressora de rede", e);
        }
    }

    /** {@code DLE EOT 4}: bits 5 e 6 ligados = fim do papel. */
    private static void checkPaper(OutputStream out, InputStream in) throws IOException, PrintFailedException {
        out.write(new byte[]{0x10, 0x04, 0x04});
        out.flush();
        try {
            int status = in.read();
            if (status >= 0 && (status & 0x60) == 0x60) throw new PrintFailedException("Impressora sem papel");
        } catch (SocketTimeoutException ignored) {
            // impressora não responde a status em tempo real: tudo bem
        }
    }
}
