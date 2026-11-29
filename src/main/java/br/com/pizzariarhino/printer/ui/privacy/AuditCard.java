package br.com.pizzariarhino.printer.ui.privacy;

import br.com.pizzariarhino.printer.lgpd.AuditLog;
import br.com.pizzariarhino.printer.ui.components.Card;
import javafx.collections.FXCollections;
import javafx.scene.control.ListView;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Últimas ações de privacidade (sem os dados apagados). */
class AuditCard extends Card {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault());
    private final ListView<String> list = new ListView<>();

    AuditCard() {
        super("Log de auditoria");
        list.setPrefHeight(150);
        list.setPlaceholder(new javafx.scene.control.Label("Nenhuma ação registrada"));
        getChildren().add(list);
    }

    void load(List<AuditLog.Entry> entries) {
        list.setItems(FXCollections.observableArrayList(entries.stream()
                .map(e -> WHEN.format(e.at()) + "  ·  " + e.action() + "  ·  " + e.affected() + " registro(s)"
                        + (e.detail() == null ? "" : "  ·  " + e.detail()))
                .toList()));
    }
}
