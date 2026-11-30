/*
 * Rhino Printer — impressão automática das comandas da Pizzaria Rhino.
 *
 *   ./gradlew build        compila e roda os testes
 *   ./gradlew run          abre a aplicação (use -Pdev para gravar as comandas em .txt, sem impressora)
 *   ./gradlew packageExe   gera build/dist/RhinoPrinter-Setup-<versão>.exe (só no Windows, com WiX instalado)
 */

import org.gradle.internal.os.OperatingSystem

plugins {
    application
    id("org.openjfx.javafxplugin") version "0.1.0"
    id("org.beryx.runtime") version "1.13.1"
}

group = "br.com.pizzariarhino"
version = "1.0.2"

java {
    toolchain { languageVersion = JavaLanguageVersion.of(21) }
}

repositories { mavenCentral() }

javafx {
    version = "21.0.5"
    modules = listOf("javafx.controls")
}

/*
 * O jar do SQLite traz bibliotecas nativas de todos os sistemas (~24 MB). Cada build leva só as do sistema
 * em que roda: o .exe é gerado no Windows, então leva só as do Windows (~3 MB).
 */
val sqliteVersion = "3.47.1.0"
val sqliteFull: Configuration by configurations.creating
val sqliteNativeDir = OperatingSystem.current().let {
    when {
        it.isWindows -> "Windows"
        it.isMacOsX -> "Mac"
        else -> "Linux"
    }
}
val sqliteSlim = tasks.register<Jar>("sqliteSlim") {
    description = "sqlite-jdbc só com os nativos de $sqliteNativeDir"
    archiveFileName = "sqlite-jdbc-$sqliteVersion-$sqliteNativeDir.jar"
    destinationDirectory = layout.buildDirectory.dir("slim-libs")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from({ zipTree(sqliteFull.singleFile) }) {
        exclude { it.path.startsWith("org/sqlite/native/") && !it.path.startsWith("org/sqlite/native/$sqliteNativeDir/") }
    }
}

dependencies {
    implementation("com.fasterxml.jackson.core:jackson-databind:2.18.2")
    implementation("com.fasterxml.jackson.datatype:jackson-datatype-jsr310:2.18.2")
    // SQLite sem os arquivos nativos dos outros sistemas (ver "sqliteSlim" abaixo)
    sqliteFull("org.xerial:sqlite-jdbc:$sqliteVersion") { isTransitive = false }
    implementation(files(sqliteSlim))
    implementation("net.java.dev.jna:jna-platform:5.15.0")
    implementation("org.slf4j:slf4j-api:2.0.16")
    implementation("ch.qos.logback:logback-classic:1.5.12")

    testImplementation(platform("org.junit:junit-bom:5.11.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

application {
    mainClass = "br.com.pizzariarhino.printer.Launcher"
    applicationName = "RhinoPrinter"
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = 21
}

tasks.test {
    useJUnitPlatform()
    systemProperty("file.encoding", "UTF-8")
}

tasks.named<JavaExec>("run") {
    // -Pdev: dados em ./dev-data e impressora "arquivo" (comandas em .txt)
    if (project.hasProperty("dev")) {
        systemProperty("rhino.dataDir", layout.projectDirectory.dir("dev-data").asFile.absolutePath)
        systemProperty("rhino.dev", "true")
    }
}

val appVersion = version.toString()

/*
 * Abrir o Rhino Printer quando o instalador terminar.
 * O jpackage não tem essa opção: pegamos o modelo main.wxs do próprio JDK (no Windows, na hora do build),
 * acrescentamos uma ação "abrir RhinoPrinter.exe depois de instalar" e entregamos com --resource-dir.
 * Extrair do JDK em vez de guardar uma cópia mantém o modelo sempre igual ao da versão do jpackage usada.
 */
val wixResourceDir = layout.buildDirectory.dir("wix-resources")
val launchAfterInstall = """
    <!-- Rhino Printer: abre o programa ao terminar a instalação (não na desinstalação nem em reparo) -->
    <CustomAction Id="RhinoLaunchApp" Directory="INSTALLDIR" ExeCommand="&quot;[INSTALLDIR]RhinoPrinter.exe&quot;"
                  Return="asyncNoWait" Impersonate="yes" />
    <InstallExecuteSequence>
      <Custom Action="RhinoLaunchApp" After="InstallFinalize">NOT Installed AND NOT REMOVE</Custom>
    </InstallExecuteSequence>
"""
val prepareWixResources = tasks.register("prepareWixResources") {
    group = "distribution"
    description = "Gera build/wix-resources/main.wxs (modelo do jpackage + abrir o programa ao terminar)."
    onlyIf { OperatingSystem.current().isWindows }
    val outDir = wixResourceDir
    val jdkHome = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(21) }
        .map { it.metadata.installationPath.asFile }
    outputs.dir(outDir)
    doLast {
        val home = jdkHome.get()
        val tmp = temporaryDir.apply { deleteRecursively(); mkdirs() }
        val proc = ProcessBuilder(
            File(home, "bin/jimage.exe").path, "extract", "--dir", tmp.path,
            "--include", "regex:.*/resources/main\\.wxs", File(home, "lib/modules").path,
        ).inheritIO().start()
        check(proc.waitFor() == 0) { "jimage não conseguiu extrair o main.wxs do JDK em $home" }
        val template = tmp.walkTopDown().firstOrNull { it.name == "main.wxs" }
            ?: error("main.wxs não encontrado no JDK em $home")
        val xml = template.readText()
        check(xml.contains("</Product>") && xml.contains("\"INSTALLDIR\"")) {
            "O modelo main.wxs deste JDK mudou (sem </Product> ou INSTALLDIR): revise launchAfterInstall"
        }
        val dir = outDir.get().asFile.apply { mkdirs() }
        File(dir, "main.wxs").writeText(xml.replace("</Product>", launchAfterInstall + "  </Product>"))
        logger.lifecycle("main.wxs com 'abrir ao terminar' gerado a partir de $template")
    }
}

/* Imagem com o Java embutido (jlink) + instalador .exe (jpackage + WiX). */
runtime {
    // só os idiomas usados (R$, datas em português) e módulos compactados: o Java embutido cai de ~117 para ~58 MB
    options = listOf("--strip-debug", "--no-header-files", "--no-man-pages", "--include-locales=en,pt-BR", "--compress=zip-6")
    modules = listOf(
        "java.base", "java.desktop", "java.net.http", "java.sql", "java.logging", "java.naming",
        "java.management", "java.xml", "jdk.charsets", "jdk.crypto.ec", "jdk.localedata",
        "jdk.unsupported", "jdk.zipfs",
    )
    jpackage {
        imageName = "RhinoPrinter"
        installerName = "RhinoPrinter-Setup"
        installerType = "exe"
        appVersion = appVersion
        imageOptions = listOf(
            "--icon", "src/main/packaging/rhino.ico",
            "--vendor", "Pizzaria Rhino",
            "--description", "Impressão automática das comandas",
        )
        installerOptions = listOf(
            "--win-menu", "--win-menu-group", "Pizzaria Rhino",
            "--win-shortcut", "--win-dir-chooser", "--win-per-user-install",
            // mesmo UUID em todas as versões: reinstalar por cima atualiza (config e histórico ficam no %APPDATA%)
            "--win-upgrade-uuid", "6f1d2c4e-8b3a-4d5f-9e21-b3121a6f0507",
            // main.wxs com "abrir o programa ao terminar" (gerado por prepareWixResources)
            "--resource-dir", wixResourceDir.get().asFile.absolutePath,
            "--vendor", "Pizzaria Rhino",
            "--description", "Impressão automática das comandas",
        )
    }
}

tasks.named("jpackage") { dependsOn(prepareWixResources) }

/** Gera o instalador e copia para build/dist/RhinoPrinter-Setup-<versão>.exe. */
tasks.register<Copy>("packageExe") {
    group = "distribution"
    description = "Gera build/dist/RhinoPrinter-Setup-$appVersion.exe (Windows + WiX)."
    dependsOn("jpackage")
    from(layout.buildDirectory.dir("jpackage")) { include("*.exe") }
    into(layout.buildDirectory.dir("dist"))
    rename { "RhinoPrinter-Setup-$appVersion.exe" }
}
