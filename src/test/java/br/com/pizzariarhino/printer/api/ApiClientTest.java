package br.com.pizzariarhino.printer.api;

import br.com.pizzariarhino.printer.api.dto.PrinterIdentity;
import br.com.pizzariarhino.printer.config.PrintTrigger;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** /printer/me e PUT /printer/settings contra um servidor HTTP local. */
class ApiClientTest {

    private HttpServer server;

    @AfterEach
    void tearDown() {
        if (server != null) server.stop(0);
    }

    private ApiClient client(String meBody, AtomicReference<String> putBody, boolean hasSettingsRoute) throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/printer/me", ex -> {
            byte[] b = meBody.getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, b.length);
            ex.getResponseBody().write(b);
            ex.close();
        });
        server.createContext("/api/printer/settings", ex -> {
            if (!hasSettingsRoute || !"PUT".equals(ex.getRequestMethod())) {
                ex.sendResponseHeaders(404, -1);
                ex.close();
                return;
            }
            putBody.set(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] b = meBody.replace("ON_ACCEPT", "ON_RECEIVE").getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, b.length);
            ex.getResponseBody().write(b);
            ex.close();
        });
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort() + "/api";
        return new ApiClient(() -> base, () -> "rhp_x");
    }

    private static final String ME = """
            {"printer":{"id":1,"name":"Cozinha"},"store":{"id":1,"name":"Uberaba"},"settings":{"printTrigger":"ON_ACCEPT"}}""";

    @Test
    void readsPrintTriggerFromMe() throws Exception {
        PrinterIdentity me = client(ME, new AtomicReference<>(), true).me();
        assertEquals(PrintTrigger.ON_ACCEPT, me.printTrigger());
        assertEquals("Conectado à loja Uberaba (impressora Cozinha)", me.describe());
    }

    @Test
    void oldApiWithoutSettingsGivesNull() throws Exception {
        PrinterIdentity me = client("{\"printer\":{\"id\":1,\"name\":\"C\"},\"store\":{\"id\":1,\"name\":\"U\"}}",
                new AtomicReference<>(), true).me();
        assertNull(me.printTrigger());
    }

    @Test
    void unknownTriggerValueIsIgnored() throws Exception {
        assertNull(client(ME.replace("ON_ACCEPT", "ON_SOMETHING_NEW"), new AtomicReference<>(), true).me().printTrigger());
    }

    @Test
    void putsNewTrigger() throws Exception {
        AtomicReference<String> body = new AtomicReference<>();
        PrinterIdentity me = client(ME, body, true).updatePrintTrigger(PrintTrigger.ON_RECEIVE);
        assertEquals("{\"printTrigger\":\"ON_RECEIVE\"}", body.get());
        assertEquals(PrintTrigger.ON_RECEIVE, me.printTrigger());
    }

    @Test
    void oldApiWithoutRouteExplainsUpdate() throws Exception {
        ApiException e = assertThrows(ApiException.class,
                () -> client(ME, new AtomicReference<>(), false).updatePrintTrigger(PrintTrigger.ON_RECEIVE));
        assertTrue(e.getMessage().contains("atualize a API"));
    }
}
