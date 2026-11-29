package br.com.pizzariarhino.printer.api;

import br.com.pizzariarhino.printer.api.dto.PrintPayload;
import br.com.pizzariarhino.printer.api.dto.PrinterIdentity;
import br.com.pizzariarhino.printer.api.dto.RemotePrinterSettings;
import br.com.pizzariarhino.printer.config.PrintTrigger;
import com.fasterxml.jackson.core.type.TypeReference;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.function.Supplier;

/**
 * Chamadas simples (não-stream) às rotas {@code /printer/*} da API da pizzaria.
 * Endereço e chave são lidos a cada chamada, então trocar na tela vale na hora.
 */
public class ApiClient {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final HttpClient http;
    private final Supplier<String> baseUrl;
    private final Supplier<String> key;

    public ApiClient(Supplier<String> baseUrl, Supplier<String> key) {
        this(HttpClient.newBuilder().connectTimeout(TIMEOUT).build(), baseUrl, key);
    }

    public ApiClient(HttpClient http, Supplier<String> baseUrl, Supplier<String> key) {
        this.http = http;
        this.baseUrl = baseUrl;
        this.key = key;
    }

    /** Monta uma requisição autenticada para {@code path} (ex.: "/printer/me"). */
    public static HttpRequest.Builder request(String baseUrl, String key, String path) {
        return HttpRequest.newBuilder(URI.create(baseUrl + path))
                .header("Authorization", "Bearer " + key)
                .header("User-Agent", "RhinoPrinter");
    }

    /** {@code GET /printer/me}: valida a chave e devolve impressora + loja. */
    public PrinterIdentity me() throws ApiException {
        return me(baseUrl.get(), key.get());
    }

    /** Igual a {@link #me()}, mas com endereço e chave ainda não salvos (botão "Testar conexão"). */
    public PrinterIdentity me(String base, String testKey) throws ApiException {
        HttpResponse<String> res = send(request(base, testKey, "/printer/me").timeout(TIMEOUT).GET().build());
        expectOk(res);
        return parse(res.body(), new TypeReference<>() {
        });
    }

    /** {@code PUT /printer/settings}: muda quando a loja imprime sozinha. Devolve o novo {@code /me}. */
    public PrinterIdentity updatePrintTrigger(PrintTrigger trigger) throws ApiException {
        return updatePrintTrigger(baseUrl.get(), key.get(), trigger);
    }

    /** Igual ao anterior, com endereço e chave informados (assistente, antes de salvar). */
    public PrinterIdentity updatePrintTrigger(String base, String k, PrintTrigger trigger) throws ApiException {
        String body;
        try {
            body = Json.mapper().writeValueAsString(new RemotePrinterSettings(trigger));
        } catch (IOException e) {
            throw new ApiException("Erro ao montar a requisição", e);
        }
        HttpRequest req = request(base, k, "/printer/settings")
                .timeout(TIMEOUT)
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> res = send(req);
        if (res.statusCode() == 404) {
            throw new ApiException("A API ainda não tem a opção \"imprimir ao chegar\" (atualize a API)", 404);
        }
        expectOk(res);
        return parse(res.body(), new TypeReference<>() {
        });
    }

    /** {@code GET /printer/jobs}: pendentes agora (alternativa ao stream). */
    public List<PrintPayload> pendingJobs(int width, boolean ascii) throws ApiException {
        String q = "/printer/jobs?width=" + width + "&ascii=" + (ascii ? 1 : 0);
        HttpResponse<String> res = send(request(baseUrl.get(), key.get(), q).timeout(TIMEOUT).GET().build());
        expectOk(res);
        return parse(res.body(), new TypeReference<>() {
        });
    }

    /** {@code POST /printer/jobs/{jobId}/printed}: confirma a impressão. */
    public AckResult confirmPrinted(long jobId) throws ApiException {
        HttpRequest req = request(baseUrl.get(), key.get(), "/printer/jobs/" + jobId + "/printed")
                .timeout(TIMEOUT)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        HttpResponse<String> res = send(req);
        return switch (res.statusCode()) {
            case 200, 201, 204 -> AckResult.CONFIRMED;
            case 404 -> AckResult.NOT_FOUND;
            case 401 -> throw new UnauthorizedException();
            default -> throw new ApiException("A API respondeu " + res.statusCode(), res.statusCode());
        };
    }

    private HttpResponse<String> send(HttpRequest req) throws ApiException {
        try {
            return http.send(req, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new ApiException("Sem conexão com a API", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException("Interrompido", e);
        } catch (IllegalArgumentException e) {
            throw new ApiException("Endereço da API inválido", e);
        }
    }

    private static void expectOk(HttpResponse<String> res) throws ApiException {
        if (res.statusCode() == 401) throw new UnauthorizedException();
        if (res.statusCode() / 100 != 2) throw new ApiException("A API respondeu " + res.statusCode(), res.statusCode());
    }

    private static <T> T parse(String body, TypeReference<T> type) throws ApiException {
        try {
            return Json.mapper().readValue(body, type);
        } catch (IOException e) {
            throw new ApiException("Resposta da API em formato inesperado", e);
        }
    }
}
