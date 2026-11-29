# Rhino Printer

Aplicação desktop para Windows que fica ligada no computador do balcão/cozinha de **uma loja** da Pizzaria Rhino
e **imprime sozinha, na impressora térmica, cada pedido aceito** (site e balcão). A especificação completa está em
[PROMPT.md](PROMPT.md).

Java 21 · JavaFX 21 · Gradle (Kotlin DSL) · SQLite · ESC/POS · jpackage + WiX.

---

## Abrir no IntelliJ e rodar

1. **File → Open…** e escolha a pasta `rhino-printer/`. O IntelliJ reconhece o Gradle sozinho.
2. Em **Settings → Build Tools → Gradle**, use **Gradle JVM = 21**.
3. Rode pelo painel Gradle (`application → run`) ou pelo terminal:

```bash
./gradlew build          # compila e roda os testes
./gradlew run            # abre a aplicação (dados no %APPDATA%\RhinoPrinter)
./gradlew run -Pdev      # modo desenvolvimento: dados em ./dev-data e impressora "arquivo"
```

> Não rode a classe `App` direto: o ponto de entrada é `br.com.pizzariarhino.printer.Launcher`.

Na primeira abertura aparece o **assistente**: aviso de privacidade → endereço da API + chave `rhp_...`
(criada no painel web, em **Impressoras**) → impressora e página de teste → iniciar com o Windows.

## Testar sem impressora (transporte de arquivo)

Em **Configurações da impressora → Tipo**, escolha **"Arquivo .txt (teste, sem impressora)"**
(com `-Pdev` ele já vem escolhido). Cada comanda vira dois arquivos na pasta `comandas-txt/` dentro da pasta de dados:

- `…-Pedido_#12.txt`: a comanda em texto (UTF-8), como sairia no papel;
- `…-Pedido_#12.bin`: os bytes ESC/POS exatos que iriam para a impressora (veja com `xxd`).

Para **simular impressora desligada**, crie um arquivo vazio chamado `OFFLINE` nessa pasta: os pedidos ficam como
"Falhou", aparece o alerta e a aplicação tenta de novo a cada 30 s. Apague o arquivo e eles saem sozinhos, em ordem.

## Gerar o instalador `.exe`

O `.exe` só pode ser gerado **no Windows** (o jpackage não gera instalador de outro sistema).

1. Instale o **JDK 21** (ex.: Temurin 21) e deixe-o no `JAVA_HOME`.
2. Instale o **WiX Toolset 3.14** (<https://github.com/wixtoolset/wix3/releases>, arquivo `wix314.exe`) e coloque a
   pasta `bin` dele no `PATH` (ex.: `C:\Program Files (x86)\WiX Toolset v3.14\bin`).
   Teste com `candle -?` num terminal novo.
   O jpackage do JDK 21 usa o **WiX 3**. O WiX 4/5 só é aceito a partir do JDK 24.
3. Rode:

```bat
gradlew.bat packageExe
```

Resultado: `build\dist\RhinoPrinter-Setup-1.0.0.exe`. Ele instala para o usuário atual (sem administrador), com o
Java embutido, atalho na área de trabalho e no menu Iniciar (grupo "Pizzaria Rhino") e pergunta a pasta de instalação.
Para mudar a versão, altere `version` no [build.gradle.kts](build.gradle.kts). O `--win-upgrade-uuid` é fixo, então
instalar uma versão nova por cima atualiza a anterior e mantém configuração e histórico, que ficam no `%APPDATA%`.

Outras tasks úteis: `./gradlew runtime` gera só a imagem com o Java embutido em `build/image/` (funciona em qualquer
sistema, bom para testar), e `./gradlew jpackageImage` gera a pasta da aplicação sem instalador.

## Onde ficam os dados

Tudo em `%APPDATA%\RhinoPrinter\` (ex.: `C:\Users\loja\AppData\Roaming\RhinoPrinter`). Fora do Windows, em `~/.rhino-printer`.

| Arquivo/pasta | O que é |
| --- | --- |
| `settings.json` | configurações (sem a chave) |
| `printer-key.bin` | chave da impressora, criptografada com o **DPAPI** do Windows (só o mesmo usuário abre) |
| `rhino-printer.db` | SQLite: histórico, fila de confirmações pendentes e log de auditoria LGPD |
| `logs\rhino-printer.log` | log rotativo diário, guardado por 7 dias. Só traz nº do pedido e jobId, sem dados de clientes e sem a chave |
| `comandas-txt\` | saída do transporte de arquivo |
| `aviso-privacidade.txt` | (opcional) crie para substituir o aviso de privacidade padrão |

A tela **Sobre** abre essas pastas e exporta um **diagnóstico** (.zip com logs e configuração, sem a chave e sem o banco).

## Como funciona

```
API ──SSE /printer/stream──▶ PrinterStreamClient ──▶ JobProcessor (1 thread, em ordem)
                               │ watchdog 60 s            │ 1. já impresso? só confirma
                               │ backoff 2 s…60 s         │ 2. grava RECEBIDO no SQLite
                               │ 401 → para               │ 3. imprime pendentes em ordem
                                                          │ 4. IMPRESSO + fila de confirmação (mesma transação)
                                                          ▼
                                    AckQueue ──POST /printer/jobs/{id}/printed──▶ API
                                    (reenvia a cada 15 s e ao reconectar, até 204/404)
```

- **Sem duplicidade:** o trabalho é marcado como impresso e entra na fila de confirmação na mesma transação SQLite.
  Se a API reenviar um trabalho já impresso, ele não é impresso de novo, só reconfirmado.
- **Falha de impressão:** fica "Falhou" com o motivo, não é confirmado (a API reenvia), gera alerta no painel e na
  bandeja, e é tentado de novo a cada 30 s. Enquanto um pedido mais antigo falha, os novos esperam, para não sair
  fora de ordem.
- **Quando imprimir:** no assistente (passo 3) e em Configurações da impressora → "Quando imprimir", escolha
  **ao aceitar o pedido** (padrão) ou **assim que o pedido chegar**, sem esperar o aceite. A escolha fica gravada na API
  (`PUT /printer/settings`), porque é a API que cria o trabalho de impressão no momento certo, e vale para todas as
  impressoras da loja. Cada pedido sai automaticamente uma vez só: se já saiu ao chegar, não sai de novo ao ser aceito.
  Pedido lançado no balcão já "em preparo" sai na hora nos dois modos.
- **Pausar impressão:** os pedidos continuam chegando e ficam como "Recebido". Ao retomar, saem todos, em ordem.
- **LGPD:** depois do prazo de retenção (padrão 7 dias), nome → iniciais, telefone → 4 últimos dígitos, endereço,
  observações e comanda apagados. O registro anonimizado é apagado após 90 dias. A tela Privacidade exporta, anonimiza
  ou apaga os dados de um cliente, e cada ação fica no log de auditoria.

### Estrutura do código

```
src/main/java/br/com/pizzariarhino/printer/
  Launcher, App, AppContext, StartOptions   entrada, JavaFX, montagem dos serviços
  config/        Settings, SettingsStore, SecretStore, AppPaths, enums; secret/ (DPAPI)
  api/           ApiClient, Json, exceções; dto/ (records do contrato); sse/ (parser, backoff, stream)
  printing/      PrinterService, EscPosBuilder, TicketRenderer, TestPage; transports/ (Windows, rede, arquivo)
  jobs/          JobProcessor, AckQueue, AckRepository
  history/       Database, HistoryRepository, HistoryService, RetentionJob
  lgpd/          Anonymizer, PrivacyService, AuditLog, PrivacyNotice
  status/        StatusHub (serviços publicam, telas e bandeja escutam)
  system/        SingleInstance, AutoStart, Diagnostics, OsInfo; tray/ (ícone da bandeja)
  ui/            shell/ (janela + menu), dashboard/, history/ (+ modal/), settings/, connection/,
                 privacy/ (+ modal/), about/, wizard/ (+ steps/), components/ (peças reutilizadas)
src/main/resources/  css/app.css, text/aviso-privacidade.txt, logback.xml
src/main/packaging/  rhino.ico (ícone do instalador)
```

As telas são montadas em código JavaFX (sem FXML), cada uma na sua pasta, e os diálogos ficam em `modal/`.

## Testes

`./gradlew test` roda testes JUnit 5 para:

- o leitor SSE, inclusive contra um servidor HTTP local: eventos, cabeçalho de autenticação, parada no 401 e reconexão;
- o backoff;
- a formatação ESC/POS: página de código, destaque, vias, corte, gaveta e réguas;
- o repositório SQLite e a retenção/anonimização;
- a fila de confirmação: offline, ordem, persistência após reiniciar;
- o processador: sem duplicidade, falha seguida de retomada em ordem, pausa.

## Limitações conhecidas

- **Impressora USB desligada:** pelo spooler, a aplicação só detecta a falha se o Windows marcar a impressora como
  offline ou com erro. A maioria dos drivers de térmica faz isso ao desligar ou desconectar, mas alguns aceitam o
  trabalho na fila mesmo assim, e nesse caso ele sai quando a impressora volta. A impressora de rede (porta 9100) é
  detectada na hora, inclusive falta de papel.
- **Desinstalação:** o instalador padrão do jpackage não pergunta se deve apagar `%APPDATA%\RhinoPrinter`. Os dados
  ficam lá (é o que permite reinstalar sem perder nada). Para apagar, use **Privacidade → Apagar todo o histórico**
  antes de desinstalar, ou apague a pasta à mão.
- **Início com o Windows** só funciona na versão instalada pelo `.exe`, porque rodando pelo IntelliJ não há executável
  para registrar.
