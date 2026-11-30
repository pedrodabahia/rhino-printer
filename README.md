# Rhino Printer

Programa para Windows que fica ligado no computador do balcão ou da cozinha de **uma loja** da Pizzaria Rhino e
**imprime sozinho, na impressora térmica, cada pedido** (site e balcão): quando o pedido é aceito no painel ou,
se a loja preferir, assim que ele chega. A especificação original está em [PROMPT.md](PROMPT.md).

Java 21 · JavaFX 21 · Gradle (Kotlin DSL) · SQLite · ESC/POS · jpackage + WiX · GitHub Actions.

Repositório: <https://github.com/pedrodabahia/rhino-printer>

---

## Sumário

1. [Como as peças se encaixam](#1-como-as-peças-se-encaixam)
2. [Rodar no computador de desenvolvimento](#2-rodar-no-computador-de-desenvolvimento)
3. [Gerar o instalador `.exe`](#3-gerar-o-instalador-exe)
4. [Instalar e usar na loja](#4-instalar-e-usar-na-loja)
5. [Impressoras](#5-impressoras)
6. [A API que o programa usa](#6-a-api-que-o-programa-usa)
7. [Onde ficam os dados](#7-onde-ficam-os-dados)
8. [Como funciona por dentro](#8-como-funciona-por-dentro)
9. [Estrutura do código](#9-estrutura-do-código)
10. [Testes](#10-testes)
11. [Solução de problemas](#11-solução-de-problemas)
12. [Limitações conhecidas](#12-limitações-conhecidas)

---

## 1. Como as peças se encaixam

| Parte | O que é | Onde roda |
| --- | --- | --- |
| **API + banco** (`pizzaria-hino/apps/api`) | Recebe os pedidos e decide quando cada um vai para a impressora | Servidor (Render ou VPS), em Docker |
| **Site + painel** (`pizzaria-hino/apps/web`) | Cliente faz pedido; equipe aceita, cria chaves de impressora | Servidor (Render, VPS ou Vercel) |
| **Rhino Printer** (este projeto) | Recebe os pedidos da API e imprime | **PC da loja**, instalado pelo `.exe` |

O Rhino Printer **não vai em Docker nem é PWA**. Ele precisa de janela, ícone na bandeja, abrir junto com o Windows
e acesso à impressora USB instalada no Windows, e nada disso existe dentro de um container ou do navegador.
Ele é entregue como um instalador `.exe` que já leva o Java dentro: no PC da loja não é preciso instalar mais nada.

---

## 2. Rodar no computador de desenvolvimento

Precisa do **JDK 21**. O Gradle vem junto no projeto (`gradlew`).

### Linux / macOS

```bash
cd rhino-printer
./gradlew build          # compila e roda os testes
./gradlew run            # abre o programa (dados em ~/.rhino-printer)
./gradlew run -Pdev      # modo teste: dados em ./dev-data e impressora "Arquivo .txt"
```

Para fechar, use **Ctrl+C** no terminal ou **Sair** no menu da bandeja.

### Windows (a partir do código)

```bat
cd rhino-printer
gradlew.bat run
```

### IntelliJ IDEA

1. **File → Open…** e escolha a pasta `rhino-printer/`. O IntelliJ reconhece o Gradle sozinho.
2. Em **Settings → Build Tools → Gradle**, use **Gradle JVM = 21**.
3. Rode pelo painel Gradle: `application → run`.

> O ponto de entrada é `br.com.pizzariarhino.printer.Launcher`. Não rode a classe `App` direto.

### Testar sem impressora (transporte de arquivo)

Em **Configurações da impressora → Tipo**, escolha **"Arquivo .txt (teste, sem impressora)"**.
Com `-Pdev` ele já vem escolhido. Cada comanda vira dois arquivos em `comandas-txt/`, dentro da pasta de dados:

- `…-Pedido_#12.txt`: a comanda em texto, como sairia no papel;
- `…-Pedido_#12.bin`: os bytes ESC/POS exatos que iriam para a impressora (veja com `xxd`).

Para **simular impressora desligada**, crie um arquivo vazio chamado `OFFLINE` nessa pasta: os pedidos ficam como
"Falhou", aparece o alerta e o programa tenta de novo a cada 30 s. Apague o arquivo e eles saem sozinhos, em ordem.

### Testar contra a API

- **API no mesmo computador:** use `http://localhost:4000/api` no assistente e uma chave criada no painel web,
  em **Impressoras**.
- **Mesma rede local:** a API precisa aceitar conexões de fora. No `docker-compose.yml` do pizzaria-hino troque
  `127.0.0.1:4000:4000` por `4000:4000` e use `http://<ip-do-computador>:4000/api`. Faça isso só em rede de confiança.
- **De qualquer lugar, sem servidor:** um túnel temporário, por exemplo
  `cloudflared tunnel --url http://localhost:4000`, gera um `https://….trycloudflare.com`. Use `…/api` no assistente.
  Só funciona enquanto o computador e o comando estiverem ligados.

---

## 3. Gerar o instalador `.exe`

O `.exe` só pode ser gerado **no Windows**: o jpackage não gera instalador de outro sistema.
O jeito recomendado é deixar o **GitHub Actions** fazer isso num Windows da nuvem.

### Pelo GitHub Actions (recomendado)

O workflow [.github/workflows/build-exe.yml](.github/workflows/build-exe.yml) instala o Java 21 e o WiX 3, roda os
testes, gera o instalador, **confere se o Java embutido enxerga as impressoras do Windows** e guarda o `.exe`.

**Gerar sob demanda:**

```bash
git push
gh workflow run build-exe.yml
```

Ou pelo site: aba **Actions → Gerar instalador .exe → Run workflow**. Ao terminar, baixe o `.exe` em **Artifacts**,
no fim da página da execução. É preciso estar logado no GitHub.

**Gerar uma versão pública (Release):**

```bash
git tag v1.0.2
git push origin v1.0.2
```

O `.exe` aparece em <https://github.com/pedrodabahia/rhino-printer/releases>, com link direto, sem login.
É o melhor jeito de baixar no PC da loja.

### Manualmente num Windows

1. Instale as ferramentas no PowerShell:
   ```powershell
   winget install EclipseAdoptium.Temurin.21.JDK
   winget install WiXToolset.WiXToolset
   ```
   - O WiX 3 precisa do **.NET Framework 3.5**: Painel de Controle → Programas → *Ativar ou desativar recursos do
     Windows* → ".NET Framework 3.5".
   - Coloque `C:\Program Files (x86)\WiX Toolset v3.14\bin` no `PATH` e confira com `candle -?` num terminal novo.
   - O jpackage do JDK 21 usa o **WiX 3**. O WiX 4/5 só é aceito a partir do JDK 24.
2. Gere:
   ```bat
   gradlew.bat packageExe
   ```
3. Resultado: `build\dist\RhinoPrinter-Setup-<versão>.exe`.

### Versões

A versão fica em `version = "…"` no [build.gradle.kts](build.gradle.kts). A cada entrega, aumente o número
(1.0.2 → 1.0.3). O `--win-upgrade-uuid` é fixo, então **instalar a versão nova por cima atualiza a anterior** e mantém
configuração e histórico, que ficam no `%APPDATA%`.

### Tamanho do instalador

| Otimização | Onde | Ganho |
| --- | --- | --- |
| Java embutido só com os módulos usados | `runtime { modules = … }` | base |
| Só os idiomas inglês e português (`--include-locales=en,pt-BR`) | `runtime { options }` | −27 MB |
| Módulos do Java compactados (`--compress=zip-6`) | `runtime { options }` | −32 MB |
| SQLite só com os nativos do sistema onde o build roda (task `sqliteSlim`) | `build.gradle.kts` | −21 MB |

A pasta instalada cai de cerca de 145 MB para 77 MB (medido no Linux). O formato brasileiro (`R$ 1.234,50`, datas
em português) foi conferido com o Java reduzido. Se precisar de outro idioma, inclua-o em `--include-locales`.

### Abrir o programa ao terminar a instalação

O jpackage não tem essa opção. A task `prepareWixResources`, que roda só no Windows antes do `jpackage`:

1. extrai o modelo de instalador `main.wxs` do próprio JDK (com `jimage`);
2. acrescenta uma ação que executa `RhinoPrinter.exe` depois da instalação (`NOT Installed AND NOT REMOVE`);
3. grava o resultado em `build/wix-resources/`, que vai para o jpackage com `--resource-dir`.

Se uma versão futura do JDK mudar o modelo, o build para com uma mensagem clara em vez de gerar um instalador errado.
O GitHub Actions confere o resultado: instala o `.exe` em modo silencioso e falha se o programa não abrir sozinho.

### Outras tasks úteis

| Task | O que faz |
| --- | --- |
| `./gradlew runtime` | Gera só a imagem com o Java embutido em `build/image/`. Funciona em qualquer sistema |
| `./gradlew jpackageImage` | Gera a pasta da aplicação sem instalador (Windows) |
| `./gradlew packageExe` | Gera o instalador e copia para `build/dist/` (Windows + WiX) |

---

## 4. Instalar e usar na loja

### Antes de ir à loja

- A **API precisa estar acessível** pelo PC da loja, por exemplo publicada com `https://` (ver seção 6).
- Crie a **chave da impressora** no painel web, em **Impressoras**. Ela começa com `rhp_` e cada chave é de uma loja.
- Tenha o **driver da impressora** em mãos se ela for USB (ver seção 5).

### Instalação

1. Dê dois cliques no `RhinoPrinter-Setup-<versão>.exe`. Não precisa ser administrador.
2. O Windows mostra **"O Windows protegeu o computador"**, porque o instalador não é assinado. Clique em
   **Mais informações → Executar assim mesmo**. Para tirar o aviso seria preciso um certificado de assinatura de
   código, que é pago.
3. Ele instala em `%LOCALAPPDATA%\RhinoPrinter` (ou na pasta escolhida), cria atalho na área de trabalho e no menu
   Iniciar, no grupo "Pizzaria Rhino".
4. **Ao terminar, o Rhino Printer abre sozinho**, no assistente na primeira vez. Isso também acontece ao instalar uma
   versão nova por cima, mas não ao desinstalar nem ao reparar.

Se o Windows **bloquear** o instalador ou o programa, veja [Windows bloqueando](#windows-bloqueando-o-instalador-ou-o-programa).

### Assistente de primeira configuração

Abre sozinho no primeiro uso, ou quando não há chave salva:

1. **Boas-vindas + aviso de privacidade (LGPD)**: marcar "Li e concordo".
2. **Conectar à pizzaria**: endereço da API (ex.: `https://api.seudominio.com.br/api`) e a chave `rhp_…`.
   É obrigatório clicar em **Testar conexão**, que deve responder "Conectado à loja X (impressora Y)".
3. **Escolher a impressora**: **quando imprimir**, tipo, impressora, largura da bobina, página de código e
   **página de teste**.
4. **Concluir**: "Iniciar com o Windows" vem marcado.

### No dia a dia

- **Ícone na bandeja**, perto do relógio: um "R" com ponto colorido.
  - 🟢 conectado e impressora pronta;
  - 🟡 conectando ou reconectando;
  - 🔴 chave inválida, sem chave ou impressora com erro.

  Clique para abrir o painel. O botão direito abre o menu: *Abrir painel*, *Pausar/Retomar impressão*,
  *Página de teste*, *Sair*. No Windows 11 o ícone novo costuma ficar escondido na setinha **^**: arraste-o para fora.
- **Fechar a janela no X não desliga o programa.** Ele continua na bandeja, imprimindo. Para sair de verdade, use
  **Sair** no menu da bandeja, que pede confirmação.
- Ao ligar o computador, ele abre sozinho, direto na bandeja.
- As falhas de impressão aparecem como notificação do Windows e em destaque no painel.

### Telas

| Tela | O que tem |
| --- | --- |
| **Painel** | Conexão (loja, impressora, Reconectar), status da impressora, Pausar, impressos hoje, último pedido, fila de pendentes ou com falha com "Tentar de novo" |
| **Histórico de pedidos** | Busca por número, período e status; ver a comanda; **Reimprimir** (usa a comanda guardada, sem depender da API) |
| **Configurações da impressora** | **Quando imprimir**, tipo e impressora (com "Atualizar lista"), largura, página de código, vias (1 a 3), linhas de avanço, corte, destaque do "PEDIDO #N", imprimir automaticamente, gaveta, bipe, página de teste |
| **Conexão** | Endereço da API, troca de chave (com teste), iniciar com o Windows, iniciar minimizado |
| **Privacidade (LGPD)** | Aviso, prazo de retenção, busca por cliente (exportar JSON, anonimizar, apagar), apagar tudo, log de auditoria |
| **Sobre** | Versão, pastas de dados e logs, **Exportar diagnóstico** |

### Quando imprimir

Escolhido no assistente (passo 3) e em **Configurações da impressora → Quando imprimir**:

- **Quando o pedido for aceito no painel** (padrão): a comanda sai quando alguém tira o pedido de "Novo".
- **Assim que o pedido chegar**: a comanda sai na hora, sem esperar o aceite. Se o pedido for cancelado depois,
  a comanda já terá saído.

A escolha fica **gravada na API** (`PUT /printer/settings`), porque é a API que cria o trabalho de impressão no momento
certo. Ela vale para todas as impressoras da loja. Cada pedido sai automaticamente uma vez só: se já saiu ao chegar,
não sai de novo ao ser aceito. Pedido lançado no balcão já "em preparo" sai na hora nos dois modos. Se a API estiver
fora do ar ao salvar, aparece um erro e a opção volta ao que era. As outras configurações são salvas normalmente.

### Pausar impressão

Os pedidos continuam chegando e ficam como "Recebido". Ao retomar, saem todos, em ordem.

---

## 5. Impressoras

| Tipo na tela | Quando usar | O que precisa |
| --- | --- | --- |
| **USB (impressora instalada no Windows)** | Impressora ligada por cabo USB | **Driver instalado no Windows** |
| **Impressora de rede (IP)** | Impressora com cabo de rede | IP da impressora; porta 9100 |
| **Arquivo .txt (teste, sem impressora)** | Desenvolvimento e testes | Nada |

### Impressora USB (ex.: Epson TM-T20)

O programa imprime **pelo Windows**, então só enxerga o que aparece em
**Configurações → Bluetooth e dispositivos → Impressoras e scanners**.

> **Atenção:** o utilitário da Epson consegue imprimir mesmo **sem** a impressora estar instalada no Windows, porque
> fala direto com o USB. Ter impresso a página de teste pelo app da Epson **não garante** que o Rhino Printer vai
> enxergá-la.

Para instalar:

1. Baixe no site da Epson o **"EPSON Advanced Printer Driver (APD)"** do seu modelo (TM-T20, TM-T20X, TM-T88…).
2. Instale com a impressora **ligada no USB**.
3. Confirme no PowerShell:
   ```powershell
   Get-Printer | Select Name, DriverName, PortName
   ```
   A Epson deve aparecer, com porta tipo `ESDPRT001` ou `USB001`.
4. No Rhino Printer, clique em **Atualizar lista** ao lado da impressora e escolha a Epson.

Se a lista vier vazia, o programa mostra um aviso explicando que falta o driver.

### Impressora de rede

Escolha "Impressora de rede (IP)" e informe o IP. Para descobrir o IP, a maioria das térmicas imprime uma folha de
status quando é ligada segurando o botão FEED. A porta é 9100. Não precisa de driver. O programa detecta na hora
impressora desligada e falta de papel.

### Largura e acentos

- **80 mm = 48 colunas** (padrão) e **58 mm = 32 colunas**. O valor vai para a API, que monta a comanda nessa largura.
- **Página de código:** CP850 (padrão) ou CP860. Se os acentos saírem errados, troque. **ASCII** pede à API a
  comanda sem acentos.
- A **página de teste** imprime acentos, réguas de 32 e 48 colunas (a da sua bobina deve caber numa linha) e um pedido
  de exemplo.

### Ver quais impressoras o programa enxerga

Sem abrir a janela, a partir da versão 1.0.1:

```powershell
# Windows, programa instalado
$app = "$env:LOCALAPPDATA\RhinoPrinter"
& "$app\runtime\bin\java.exe" -cp "$app\app\*" br.com.pizzariarhino.printer.system.PrinterCheck
```

```bash
# Linux, a partir do código
./gradlew runtime -q
build/image/bin/java -cp "build/image/lib/*" br.com.pizzariarhino.printer.system.PrinterCheck
```

O programa também registra no log, toda vez que lista as impressoras, a linha
`Impressoras do sistema encontradas: N [nomes]`.

---

## 6. A API que o programa usa

Toda requisição leva `Authorization: Bearer rhp_…`. Cada chave pertence a uma loja.

| Rota | Para quê |
| --- | --- |
| `GET /printer/me` | Testa a chave. Devolve impressora, loja e `settings.printTrigger` |
| `PUT /printer/settings` | Corpo `{"printTrigger":"ON_ACCEPT"\|"ON_RECEIVE"}`: muda quando a loja imprime |
| `GET /printer/stream?width=48&ascii=0` | **SSE**: eventos `print` (pedido) e `ping` (a cada 25 s) |
| `GET /printer/jobs?width=48&ascii=0` | Pendentes agora (alternativa ao stream) |
| `POST /printer/jobs/{jobId}/printed` | Confirma a impressão (`204`; `404` se o trabalho não existe mais) |

Detalhes completos do contrato: [PROMPT.md](PROMPT.md), seção 3.

### Publicação da API

- **Render:** a API vai como *Web Service* Docker com `apps/api/Dockerfile` e contexto na raiz do projeto
  `pizzaria-hino`. O último estágio do Dockerfile (`render`) aplica as migrations a cada deploy e sobe a API.
  Use plano pago para a API (o grátis "dorme" sem uso) e para o Postgres (o grátis expira).
- **Vercel não serve para a API.** O stream da impressora precisa de uma conexão aberta o tempo todo, e o aviso de
  pedido novo passa pela memória do processo. Nas funções da Vercel a conexão cai e o aviso não chega à impressora.
  O site e o painel podem ficar na Vercel.
- **Atrás de nginx:** use `proxy_buffering off;` e um `proxy_read_timeout` alto em `/api/printer/stream`.
  Senão os eventos ficam presos e a comanda atrasa.
- **Mais de uma instância da API:** hoje o aviso de pedido novo fica na memória do processo. Com várias instâncias,
  ele precisaria passar por Redis ou pelo LISTEN/NOTIFY do Postgres.

---

## 7. Onde ficam os dados

Tudo em `%APPDATA%\RhinoPrinter\` (ex.: `C:\Users\loja\AppData\Roaming\RhinoPrinter`). No Linux fica em
`~/.rhino-printer`, e com `-Pdev` em `./dev-data`.

| Arquivo/pasta | O que é |
| --- | --- |
| `settings.json` | Configurações (sem a chave) |
| `printer-key.bin` | Chave da impressora, criptografada com o **DPAPI** do Windows (só o mesmo usuário abre). Fora do Windows, AES com chave local |
| `rhino-printer.db` | SQLite: histórico, fila de confirmações pendentes e log de auditoria LGPD |
| `logs\rhino-printer.log` | Log diário, guardado por 7 dias. Só traz nº do pedido, jobId e nomes de impressoras; nunca dados de clientes nem a chave |
| `comandas-txt\` | Saída do transporte de arquivo |
| `aviso-privacidade.txt` | Opcional: crie para substituir o aviso de privacidade padrão (`{dias}` e `{diasAnonimo}` viram os prazos) |

A tela **Sobre** abre essas pastas e exporta um **diagnóstico**: um `.zip` com logs e configuração, sem a chave e sem
o banco.

### LGPD

- Depois do prazo de retenção (padrão 7 dias; opções 1, 7, 15 ou 30):
  - o nome vira iniciais;
  - o telefone fica só com os 4 últimos dígitos;
  - endereço, observações e a comanda guardada são apagados.
- O registro anonimizado é apagado após 90 dias.
- A retenção roda ao abrir o programa e a cada 6 horas.
- A tela Privacidade busca um cliente por telefone ou nome e **exporta** (JSON), **anonimiza** ou **apaga** os
  registros dele. Também **apaga todo o histórico**, com confirmação dupla.
- Cada ação fica no log de auditoria, sem os dados apagados.

---

## 8. Como funciona por dentro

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

- **Conexão:** se não chegar nada em 60 s (nem `ping`), reconecta. Nas quedas, espera 2 s, 4 s, 8 s… até 60 s,
  com variação aleatória. Com `401` (chave desativada) para de tentar e mostra "Chave inválida ou desativada".
  Ao conectar, a API reenvia o que não foi confirmado nas últimas 12 h.
- **Sem duplicidade:** o trabalho é marcado como impresso e entra na fila de confirmação na mesma transação SQLite.
  Se a API reenviar um trabalho já impresso, ele não é impresso de novo, só reconfirmado.
- **Falha de impressão:** o trabalho fica "Falhou" com o motivo e não é confirmado (a API reenvia). Gera alerta no
  painel e na bandeja e é tentado de novo a cada 30 s. Enquanto um pedido mais antigo falha, os novos esperam, para
  não sair fora de ordem.
- **ESC/POS:** `ESC @` (inicializa), `ESC t` (página de código), "PEDIDO #N" em negrito e tamanho duplo, `ESC d`
  (avanço), `GS V` (corte), `ESC p` (gaveta) e `ESC B` (bipe), repetidos por via.
- **Instância única:** abrir o programa de novo traz a janela já aberta para frente, sem uma segunda conexão.
- **Encerramento:** fecha o stream, termina a impressão em andamento e deixa a fila de confirmações gravada no banco.

---

## 9. Estrutura do código

```
src/main/java/br/com/pizzariarhino/printer/
  Launcher, App, AppContext, StartOptions   entrada, JavaFX, montagem dos serviços
  config/        Settings, SettingsStore, SecretStore, AppPaths, PrinterMode, CodePage, CutMode, PrintTrigger
    secret/      DPAPI (Windows) e proteção local (outros sistemas)
  api/           ApiClient, Json, exceções
    dto/         records do contrato (PrintPayload, OrderDto, PrinterIdentity, RemotePrinterSettings…)
    sse/         SseParser, Backoff, PrinterStreamClient
  printing/      PrinterService, EscPosBuilder, TicketRenderer, TestPage, PrintOptions
    transports/  Windows (javax.print), rede (socket 9100), arquivo (.txt/.bin)
  jobs/          JobProcessor, AckQueue, AckRepository
  history/       Database, HistoryRepository, HistoryService, RetentionJob
  lgpd/          Anonymizer, PrivacyService, AuditLog, PrivacyNotice
  status/        StatusHub (serviços publicam; telas e bandeja escutam)
  system/        SingleInstance, AutoStart, Diagnostics, OsInfo, PrinterCheck
    tray/        ícone e menu da bandeja
  ui/
    shell/       janela principal + menu lateral
    dashboard/   painel
    history/     histórico (+ modal/ TicketDialog)
    settings/    configurações da impressora
    connection/  conexão
    privacy/     LGPD (+ modal/ DeleteAllDialog)
    about/       sobre
    wizard/      assistente (+ steps/ um arquivo por passo)
    components/  peças reutilizadas (+ printer/ PrinterForm, PrintTriggerChoice)
src/main/resources/   css/app.css, icons/, text/aviso-privacidade.txt, logback.xml
src/main/packaging/   rhino.ico (instalador e atalhos), rhino.png
.github/workflows/    build-exe.yml (gera o .exe no Windows do GitHub)
```

- As telas são montadas em código JavaFX, sem FXML. Cada tela fica na sua pasta e os diálogos em `modal/`.
- A lógica (api, jobs, printing, history) não depende de JavaFX.
- Para trocar o ícone, substitua `src/main/packaging/rhino.ico` (instalador e atalhos) e
  `src/main/resources/icons/rhino-*.png` (janelas, nos tamanhos 16, 32, 48 e 256 px).

---

## 10. Testes

`./gradlew test` roda 38 testes JUnit 5:

| Área | O que cobre |
| --- | --- |
| SSE | Parser; cliente contra servidor HTTP local (eventos, autenticação, parada no 401, reconexão); backoff |
| API | `/printer/me` com e sem `settings`, valor desconhecido, `PUT /printer/settings`, API antiga sem a rota |
| ESC/POS | Página de código, acentos, destaque do pedido, vias, corte, gaveta, bipe, réguas da página de teste |
| SQLite | Histórico idempotente, filtros, pendentes em ordem, contagens, anonimização e exclusão por prazo, busca por cliente |
| Fila de confirmação | Offline, ordem, persistência após reiniciar, duplicidade |
| Processador | Sem impressão duplicada, falha seguida de retomada em ordem, pausa |
| LGPD | Iniciais e últimos dígitos |

Além disso, o GitHub Actions confere, num Windows, se o Java embutido lista as mesmas impressoras que o
`Get-Printer`. Se o Windows tiver impressoras e o programa não achar nenhuma, o build falha.

Ainda sem teste automático: retenção agendada (`RetentionJob`), exportação LGPD (`PrivacyService`),
`PrinterService` e as telas.

---

## 11. Solução de problemas

| Sintoma | O que fazer |
| --- | --- |
| A Epson USB não aparece na lista | Instale o driver APD da Epson (seção 5), confira com `Get-Printer` e clique em **Atualizar lista** |
| Só aparecem os tipos USB, rede e arquivo | Normal: a impressora USB fica em **"USB (impressora instalada no Windows)"**, e a impressora em si é escolhida na lista ao lado |
| "Testar conexão" falha | Confira o endereço (termina em `/api`) e se a API está acessível desse PC: abra `<endereço>/printer/me` no navegador, que deve responder 401 |
| "Chave inválida ou desativada" | A chave foi desativada ou apagada no painel. Crie outra em **Impressoras** e troque na tela **Conexão** |
| "Quando imprimir" não salva | A API está fora do ar ou ainda não tem a rota `PUT /printer/settings`. Atualize a API |
| Acentos errados | Troque a página de código (CP850 ↔ CP860) ou use ASCII |
| Linhas quebrando | A largura não bate com a bobina: 48 colunas para 80 mm, 32 para 58 mm |
| O ícone da bandeja não aparece | No Windows 11, olhe na setinha **^** perto do relógio. No Linux/GNOME é preciso a extensão AppIndicator |
| Windows bloqueando o instalador ou o programa | Veja a seção abaixo |
| Precisa mandar informações ao suporte | **Sobre → Exportar diagnóstico** |

### Windows bloqueando o instalador ou o programa

O instalador e o programa **não têm assinatura digital** (certificado de assinatura de código). Por isso o Windows
desconfia de arquivos baixados da internet. Depende de qual proteção bloqueou:

| Mensagem | Causa | O que fazer |
| --- | --- | --- |
| Tela azul **"O Windows protegeu o computador"** | SmartScreen | **Mais informações → Executar assim mesmo** |
| "Este arquivo veio de outro computador e pode estar bloqueado" / nada acontece ao abrir | Arquivo marcado como baixado da internet | Botão direito no `.exe` → **Propriedades** → marque **Desbloquear** → OK |
| **"Controle Inteligente de Aplicativos bloqueou…"** (*Smart App Control*, Windows 11) | Bloqueia todo programa sem assinatura, **sem** opção de executar mesmo assim | Só com assinatura digital, ou desligando em Segurança do Windows → Controle de aplicativos e navegador → Controle Inteligente de Aplicativos. **Depois de desligado, o Windows não deixa religar sem reinstalar** |
| "Ameaça encontrada" / arquivo some (Microsoft Defender) | Falso positivo do antivírus com programa novo e sem assinatura | Segurança do Windows → Proteção contra vírus e ameaças → Histórico de proteção → **Permitir no dispositivo**. Também dá para enviar o arquivo à Microsoft como falso positivo |

**Solução definitiva: assinar o instalador e o `RhinoPrinter.exe`** com um certificado de assinatura de código.
Opções, da mais barata para a mais cara:

- **Azure Trusted Signing** (Microsoft): assinatura mensal barata, mas exige validar a empresa e a disponibilidade
  depende do país. Confira se atende CNPJ brasileiro.
- **Certificado OV** de uma autoridade certificadora (Sectigo, DigiCert, Certum…): algumas centenas de reais por ano.
  Desde 2023 vem num token USB ou num serviço em nuvem.

Mesmo assinado, o SmartScreen pode avisar nas primeiras instalações, até o arquivo ganhar reputação. O
*Smart App Control* e o Defender passam a aceitar. Com o certificado em mãos, a assinatura entra no GitHub Actions
(`signtool` com o certificado guardado nos *secrets* do repositório).

---

## 12. Limitações conhecidas

- **Impressora USB desligada:** pelo spooler, o programa só detecta a falha se o Windows marcar a impressora como
  offline ou com erro. A maioria dos drivers de térmica faz isso, mas alguns aceitam o trabalho na fila mesmo assim, e
  ele sai quando a impressora volta. A impressora de rede é detectada na hora, inclusive falta de papel.
- **Desinstalação:** o instalador não pergunta se deve apagar `%APPDATA%\RhinoPrinter`. Os dados ficam lá, o que
  permite reinstalar sem perder nada. Para apagar, use **Privacidade → Apagar todo o histórico** antes de desinstalar,
  ou apague a pasta à mão.
- **Início com o Windows** só funciona na versão instalada pelo `.exe`.
- **Instalador sem assinatura digital:** o Windows pode avisar ou bloquear (ver "Windows bloqueando…").
- **Atualizar com o programa aberto:** como ele fica rodando na bandeja, o instalador da versão nova pode avisar que
  há arquivos em uso. Feche-o antes pela bandeja (**Sair**). Ao terminar, o instalador abre a versão nova sozinho.
- **Comanda impressa ao chegar** não indica que o pedido ainda não foi aceito.
