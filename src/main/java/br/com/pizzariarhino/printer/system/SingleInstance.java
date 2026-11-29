package br.com.pizzariarhino.printer.system;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Garante uma só instância por usuário do Windows: trava um arquivo na pasta de dados e escuta numa porta local.
 * Se alguém abrir de novo, a segunda instância avisa a primeira ("SHOW") — que traz a janela para frente — e sai.
 */
public class SingleInstance {

    private static final String SHOW = "SHOW";

    private final Path lockFile;
    private final Path portFile;
    private FileChannel channel;
    private FileLock lock;
    private ServerSocket server;
    private volatile Runnable onShow = () -> {
    };

    public SingleInstance(Path dataDir) {
        this.lockFile = dataDir.resolve(".instance.lock");
        this.portFile = dataDir.resolve(".instance.port");
    }

    /** Tenta ser a instância principal. {@code false} = já havia outra (ela foi avisada). */
    public boolean acquire() {
        try {
            channel = FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
            lock = channel.tryLock();
        } catch (IOException e) {
            lock = null;
        }
        if (lock == null) {
            notifyRunning();
            return false;
        }
        startServer();
        return true;
    }

    /** O que fazer quando outra instância pedir para mostrar a janela. */
    public void onShowRequest(Runnable action) {
        this.onShow = action;
    }

    private void startServer() {
        try {
            server = new ServerSocket(0, 5, InetAddress.getLoopbackAddress());
            Files.writeString(portFile, String.valueOf(server.getLocalPort()));
            Thread.ofPlatform().daemon().name("single-instance").start(this::listen);
        } catch (IOException e) {
            // sem o servidor ainda funciona; só não traz a janela para frente
            LoggerFactory.getLogger(SingleInstance.class).warn("Instância única sem porta local", e);
        }
    }

    private void listen() {
        while (!server.isClosed()) {
            try (Socket s = server.accept();
                 BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8))) {
                if (SHOW.equals(in.readLine())) onShow.run();
            } catch (IOException e) {
                if (server.isClosed()) return;
            }
        }
    }

    private void notifyRunning() {
        try {
            int port = Integer.parseInt(Files.readString(portFile).trim());
            try (Socket s = new Socket(InetAddress.getLoopbackAddress(), port); OutputStream out = s.getOutputStream()) {
                out.write((SHOW + "\n").getBytes(StandardCharsets.UTF_8));
            }
        } catch (IOException | NumberFormatException e) {
            // a outra instância não respondeu; nada a fazer
        }
    }

    /** Libera a trava ao sair. */
    public void release() {
        Logger log = LoggerFactory.getLogger(SingleInstance.class);
        try {
            if (server != null) server.close();
            if (lock != null) lock.release();
            if (channel != null) channel.close();
            Files.deleteIfExists(portFile);
        } catch (IOException e) {
            log.debug("Erro ao liberar instância única", e);
        }
    }
}
