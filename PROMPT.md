# Prompt — Rhino Printer (aplicação Java de impressão automática)

> Cole este documento inteiro no assistente de IA do IntelliJ (ou entregue a quem for desenvolver).
> Ele descreve tudo o que a aplicação precisa fazer e o contrato exato da API que ela consome.
> A aplicação fica nesta pasta (`rhino-printer/`), na raiz do repositório da Pizzaria Rhino.

---

## 1. O que construir

Uma aplicação **desktop para Windows**, em **Java**, que roda no computador do balcão/cozinha de **uma loja** da Pizzaria Rhino.
Ela fica conectada à API da pizzaria e **imprime automaticamente, numa impressora térmica, cada pedido aceito** da loja (pedidos do site e do balcão).
A equipe da loja usa a aplicação para configurar a impressora, ver o histórico do que foi impresso e reimprimir.

Entrega final: **um instalador `.exe` único** (`RhinoPrinter-Setup-x.y.z.exe`).
Ele instala a aplicação com o Java embutido (o computador da loja não precisa ter Java), cria o atalho, configura o início automático com o Windows e, na primeira abertura, mostra o assistente de configuração.

## 2. Stack obrigatória

- **Java 21 (LTS)**, projeto **Gradle (Kotlin DSL)**, abrindo direto no **IntelliJ IDEA**.
- Interface: **JavaFX 21** (com CSS próprio, visual limpo; cores da marca: vermelho `#b3121a`, vinho `#6f0507`, amarelo `#ffe600`, fundo creme `#fffaf0`).
- JSON: **Jackson** (`jackson-databind` + `jackson-datatype-jsr310`).
- HTTP e SSE: **`java.net.http.HttpClient`** (nativo, sem biblioteca de SSE).
- Banco local: **SQLite** (`org.xerial:sqlite-jdbc`), arquivo em `%APPDATA%\RhinoPrinter\rhino-printer.db`.
- Impressão: **`javax.print`** enviando **bytes ESC/POS crus** para a impressora do Windows (e opção de impressora de rede via socket TCP 9100).
- Logs: **SLF4J + Logback**, arquivo rotativo em `%APPDATA%\RhinoPrinter\logs\` (7 dias). **Nunca** registrar a chave da impressora nem dados pessoais do cliente nos logs (só número do pedido e jobId).
- Empacotamento: **`jpackage`** (via plugin Gradle `org.beryx.jlink` ou task própria) gerando **`--type exe`** com WiX Toolset.
  Opções: `--win-menu`, `--win-shortcut`, `--win-dir-chooser`, `--win-per-user-install` (não exige administrador), ícone `.ico` próprio e `--app-version`.
  Documentar no README como instalar o WiX para gerar o `.exe`.
- Testes: JUnit 5 para o leitor de SSE, a formatação ESC/POS, o repositório SQLite e a fila de confirmação.

Estrutura de pacotes sugerida (organização em pastas e subpastas; nada de classes gigantes):

```
rhino-printer/
  build.gradle.kts, settings.gradle.kts, README.md, PROMPT.md
  src/main/java/br/com/pizzariarhino/printer/
    App.java                      ← entrada; instância única; decide assistente × painel
    config/      Settings, SettingsStore (JSON em %APPDATA%), SecretStore (chave protegida)
    api/         ApiClient (me, jobs, confirmar), SseClient (stream + reconexão), dto/ (records do contrato)
    printing/    PrinterService, EscPosBuilder, TicketRenderer, transports/ (WindowsPrinterTransport, NetworkTransport)
    jobs/        JobProcessor (recebe → imprime → confirma), AckQueue (confirmações pendentes)
    history/     HistoryRepository (SQLite), HistoryService, RetentionJob
    lgpd/        PrivacyService (anonimizar, exportar, apagar), PrivacyNotice
    system/      AutoStart (registro do Windows), SingleInstance, TrayIcon
    ui/          wizard/, dashboard/, history/, settings/, privacy/, components/ (cada tela em sua pasta, com controller e .fxml ou código)
  src/main/resources/  css/, icons/, fxml/, logback.xml
  src/test/java/...
```

## 3. Contrato da API (já existe; não mudar)

Base padrão: `http://localhost:4000/api` (configurável; em outro computador da rede será `http://<ip-do-servidor>:4000/api`).
Toda requisição leva o cabeçalho **`Authorization: Bearer <chave>`** (alternativa: `X-Printer-Key: <chave>`).
A chave começa com `rhp_` e é criada pelo dono no painel web, em **Impressoras**. Cada chave pertence a **uma loja**: a API só entrega pedidos daquela loja.

| Método e rota | Resposta |
| --- | --- |
| `GET /printer/me` | `200 {"printer":{"id":1,"name":"Cozinha"},"store":{"id":1,"name":"Uberaba"},"settings":{"printTrigger":"ON_ACCEPT"}}` · `401` chave inválida/desativada |
| `PUT /printer/settings` | corpo `{"printTrigger":"ON_ACCEPT"\|"ON_RECEIVE"}` → `200` (mesmo formato de `/me`) · `400` valor inválido |
| `GET /printer/stream?width=48&ascii=0` | **SSE** (`text/event-stream`), conexão que fica aberta |
| `GET /printer/jobs?width=48&ascii=0` | `200 [PrintPayload, ...]` — pendentes agora (alternativa sem stream) |
| `POST /printer/jobs/{jobId}/printed` | `204` (confirmar de novo também dá 204) · `404` trabalho inexistente/de outra loja |

`printTrigger` = quando a loja imprime sozinha: `ON_ACCEPT` (padrão) quando o pedido é aceito no painel, `ON_RECEIVE` assim que o pedido chega, sem esperar o aceite. Vale para a loja da chave (todas as impressoras dela) e fica guardado na API.

Parâmetros: `width` = colunas da comanda (24 a 80; **48 = bobina 80 mm**, **32 = 58 mm**). `ascii=1` = comanda sem acentos.

### Stream SSE

Formato padrão SSE: blocos separados por linha em branco, com linhas `event:`, `id:` e `data:` (JSON numa linha).

- `event: print` — um pedido a imprimir; `id:` = jobId; `data:` = `PrintPayload`.
- `event: ping` — a cada **25 s**, `data: {"at":"2026-11-29T14:50:00.000Z"}`. Só mantém a conexão.
- Ao conectar (e a cada reconexão), a API manda **primeiro tudo que ainda não foi confirmado nas últimas 12 h** e depois os novos, na hora.
- Se a chave for desativada ou revogada no painel, a API **fecha a conexão**; a reconexão seguinte recebe `401`.

### PrintPayload

```json
{
  "jobId": 17,
  "reason": "ACCEPTED",            // "RECEIVED" (chegou; loja com ON_RECEIVE) ou "REPRINT" (alguém clicou Imprimir no painel)
  "createdAt": "2026-11-29T22:41:10.000Z",
  "requestedBy": null,             // nome de quem pediu a reimpressão
  "ticket": "====...\n   PIZZARIA RHINO\n...",   // comanda pronta, linhas de `width` colunas, separadas por \n
  "order": {
    "id": 12, "status": "PREPARING", "source": "SITE",        // ou "MANUAL" (balcão/telefone)
    "fulfillment": "DELIVERY",                                 // ou "PICKUP"
    "customerName": "Maria", "phone": "41999998888",
    "neighborhood": "Uberaba", "street": "Rua X", "number": "10", "complement": "ap 2",
    "pickupLocation": null,
    "paymentMethod": "PIX",                                    // CREDIT | DEBIT | PIX | CASH | null
    "notes": "sem cebola",
    "total": 155.0, "hasPendingPrices": false,
    "storeId": 1, "storeName": "Uberaba", "createdByName": null,
    "createdAt": "...", "updatedAt": "...",
    "items": [{ "name": "Pizza Grande: Calabresa + Frango", "description": "Borda Catupiry", "quantity": 1, "unitPrice": 76.0 }],
    "events": [{ "status": "RECEIVED", "at": "...", "userName": null }],
    "print": { "status": "QUEUED", "printedAt": null, "printCount": 0 }
  }
}
```

Use `ticket` como layout padrão (já vem formatado). Mapeie `order` em records Java com `@JsonIgnoreProperties(ignoreUnknown = true)`, para campos novos não quebrarem a aplicação.

## 4. Fluxo de processamento (o coração da aplicação)

1. **Conexão:** abre `GET /printer/stream` com `Accept: text/event-stream` e lê linha a linha (`HttpResponse.BodyHandlers.ofLines()`) numa thread própria (virtual thread).
2. **Watchdog:** se não chegar nada (nem `ping`) em **60 s**, considera a conexão morta e reconecta.
3. **Reconexão** com backoff exponencial: 2 s, 4 s, 8 s… até 60 s, com jitter. Volta ao normal após conectar.
   - `401` → para de tentar, mostra "Chave inválida ou desativada" no painel e no ícone da bandeja, e pede nova chave.
   - Sem rede ou API fora → status "Sem conexão, tentando de novo…".
4. **Evento `print`:**
   - Se o `jobId` já consta como impresso no SQLite local, **não imprime de novo**; só reenvia a confirmação.
   - Senão, grava no histórico como `RECEBIDO`, imprime e, **só se a impressão der certo**, grava `IMPRESSO` e confirma com `POST /printer/jobs/{jobId}/printed`.
5. **Confirmação que falhar** (rede caiu) vai para a fila `AckQueue` (persistida no SQLite) e é reenviada até dar 204/404. Assim não há reimpressão em duplicidade.
6. **Falha de impressão** (impressora desligada, sem papel, offline): grava `FALHOU` com o motivo, **não confirma** (a API vai reenviar na próxima reconexão), mostra alerta visível no painel e notificação na bandeja, e tenta de novo automaticamente a cada 30 s enquanto o trabalho estiver pendente.
7. Processar **um trabalho por vez, em ordem** (fila single-thread), para as comandas não se misturarem.
8. **Botão "Reconectar agora"** no painel; e, ao iniciar, um `GET /printer/me` para validar a chave e mostrar o nome da loja.

## 5. Impressão ESC/POS

- **Listar as impressoras do Windows** (`PrintServiceLookup.lookupPrintServices`) e enviar bytes crus (`DocFlavor.BYTE_ARRAY.AUTOSENSE`).
- **Opção "impressora de rede"**: IP + porta (padrão 9100), envio por socket.
- **Montagem dos bytes:**
  - `ESC @` (inicializar);
  - página de código configurável: **CP850**, **CP860** (português) ou **ASCII** (pede `ascii=1` à API);
  - texto codificado no charset escolhido;
  - cabeçalho em negrito/tamanho duplo (`ESC E`, `GS !`) para "PEDIDO #N", quando habilitado;
  - avanço de N linhas ao final;
  - corte de papel `GS V` (parcial/total/sem corte);
  - opcional: abrir gaveta (`ESC p`) e bipe.
- **Configurações da impressora** (tela própria):
  - impressora (lista do Windows ou rede);
  - largura (80 mm = 48 colunas / 58 mm = 32 colunas; o valor vai no `width` da URL);
  - página de código;
  - número de vias (1 a 3);
  - linhas de avanço;
  - tipo de corte;
  - destaque do número do pedido;
  - **quando imprimir**: ao aceitar o pedido ou assim que ele chegar (sem esperar o aceite), gravado na API com `PUT /printer/settings` (também no passo 3 do assistente);
  - imprimir automaticamente (liga/desliga, com "pausar impressão" rápido no painel);
  - botão **"Imprimir página de teste"**, que imprime acentos, réguas de 32/48 colunas e um pedido de exemplo.
- **Reimpressão local** pelo histórico (usa o `ticket` guardado), sem depender da API.

## 6. Telas (o painel que a loja usa)

Janela principal com menu lateral. Fechar a janela **minimiza para a bandeja**; sair só pelo menu da bandeja (com confirmação).

1. **Assistente de primeira configuração** (abre sozinho no primeiro uso, ou se não houver chave):
   1. boas-vindas + aviso de privacidade (LGPD) com botão "Li e concordo";
   2. endereço da API (padrão `http://localhost:4000/api`) e chave `rhp_...` (campo de senha com "mostrar"), com botão **"Testar conexão"** que chama `/printer/me` e mostra "Conectado à loja Uberaba (impressora Cozinha)";
   3. escolha da impressora, largura e página de código, com **página de teste**;
   4. "Iniciar com o Windows" (marcado por padrão) → concluir.
2. **Painel (início):**
   - status da conexão (Conectado / Reconectando / Chave inválida), loja e impressora;
   - status da impressora (Pronta / Erro + motivo);
   - pedidos impressos hoje;
   - último pedido impresso;
   - fila de pendentes ou com falha (com "Tentar de novo");
   - botões "Pausar impressão" e "Reconectar".
3. **Histórico de pedidos:**
   - lista do SQLite local: data/hora, nº do pedido, tipo (entrega/retirada), origem (site/balcão), motivo (automático/reimpressão), status (impresso/falhou) e total;
   - busca por número, filtro por data e status;
   - ao abrir, mostra a comanda;
   - botão **"Reimprimir"**.
4. **Configurações da impressora:** seção 5.
5. **Conexão:** endereço da API, troca de chave (com teste), "Iniciar com o Windows", "Iniciar minimizado".
6. **Privacidade (LGPD):** seção 7.
7. **Sobre:** versão, pasta de dados, abrir pasta de logs, "Exportar diagnóstico" (zip com logs e configuração **sem a chave e sem dados pessoais**).

Ícone na bandeja com cor por status (verde conectado, amarelo reconectando, vermelho erro/sem chave) e menu: Abrir painel, Pausar/Retomar impressão, Página de teste, Sair.

## 7. LGPD (dados pessoais dos clientes)

Os pedidos trazem nome, telefone e endereço de clientes. Tratar assim:

- **Minimização:** o histórico local guarda o necessário para reimprimir e consultar. Após o prazo de retenção, os dados pessoais são anonimizados: nome vira iniciais, telefone fica só com os 4 últimos dígitos, endereço e observações são apagados e o `ticket` guardado é descartado.
- **Retenção configurável:**
  - comanda completa por **7 dias** (padrão; opções 1, 7, 15 ou 30);
  - registro anonimizado por **90 dias**; depois é apagado;
  - o `RetentionJob` roda ao iniciar e a cada 6 horas.
- **Aviso de privacidade** no assistente e na tela Privacidade: explica que dados são tratados, para quê (preparar e entregar o pedido), por quanto tempo e quem é o controlador (a pizzaria). O texto é editável num arquivo de recursos.
- **Direitos do titular** (tela Privacidade):
  - buscar por telefone ou nome e **exportar** em JSON os registros daquele cliente;
  - **apagar/anonimizar** os registros daquele cliente;
  - **apagar todo o histórico local**, com confirmação dupla;
  - cada ação é registrada num log de auditoria local, sem os dados apagados.
- **Segurança:**
  - chave da impressora guardada **criptografada** com Windows DPAPI (via JNA `Crypt32Util`) e nunca exibida inteira depois de salva (só `rhp_abc…`);
  - banco e configurações ficam no `%APPDATA%` do usuário;
  - nada de dados pessoais em logs, diagnósticos ou mensagens de erro;
  - suportar `https://` no endereço da API.

## 8. Sistema

- **Início com o Windows:** valor em `HKCU\Software\Microsoft\Windows\CurrentVersion\Run` apontando para o `.exe` instalado com `--minimized` (via JNA `Advapi32Util`). O liga/desliga fica na tela Conexão. Ao iniciar assim, abre só na bandeja.
- **Instância única:** um lock em arquivo/porta local. Abrir de novo traz a janela já aberta para frente, sem criar uma segunda conexão.
- **Encerramento limpo:** fecha o stream, conclui a impressão em andamento e grava a fila de confirmações.
- **Desinstalação:** pergunta se apaga os dados locais (`%APPDATA%\RhinoPrinter`).
- **Atualizar a versão** reinstalando por cima mantém configuração e histórico.

## 9. Critérios de aceite (testar com uma impressora real)

1. Instalar pelo `.exe` num Windows sem Java → o assistente abre → chave testada → página de teste sai com acentos corretos.
2. No painel web, aceitar um pedido → a comanda sai em até **2 s** e o pedido aparece como "Impresso" no painel web.
3. Clicar "Imprimir" no painel web → sai com "*** REIMPRESSÃO ***".
4. Desligar a impressora e aceitar um pedido → aparece "Falhou" + alerta. Ligar de novo → imprime sozinho e confirma.
5. Tirar o cabo de rede e aceitar dois pedidos → ao voltar, os dois saem **uma vez cada**, em ordem.
6. Desativar a chave no painel web → a aplicação mostra "Chave inválida ou desativada" e para de tentar em loop.
7. Reiniciar o Windows → a aplicação volta sozinha na bandeja, conectada.
8. Bobina de 58 mm (largura 32) e de 80 mm (48) saem sem linha quebrada.
9. Após o prazo de retenção (testar com 1 dia e relógio adiantado), o histórico fica anonimizado.

## 10. Entregáveis

- Código completo nesta pasta, compilando com `./gradlew build` e rodando com `./gradlew run`.
- Task `./gradlew packageExe` (ou equivalente) gerando `build/dist/RhinoPrinter-Setup-<versão>.exe`.
- `README.md` desta pasta explicando:
  - como abrir no IntelliJ e rodar;
  - como gerar o `.exe` (JDK 21 + WiX);
  - onde ficam dados e logs;
  - como testar sem impressora, com um "transporte de arquivo" que grava as comandas em `.txt` (útil em desenvolvimento).
- Comentários em português nas classes e métodos públicos, explicando o que fazem.
