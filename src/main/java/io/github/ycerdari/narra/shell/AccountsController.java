package io.github.ycerdari.narra.shell;

import io.github.ycerdari.narra.domain.Workspace.Account;
import io.github.ycerdari.narra.domain.Workspace.Role;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import static io.github.ycerdari.narra.shell.Visuals.*;

public final class AccountsController {
    @FXML private Button addAccount, refreshAccounts, updateAccount;
    @FXML private Label notice, accountCount, selectedName, currentAccess, emptySelection, selfHint, scope;
    @FXML private TextField accountSearch;
    @FXML private ComboBox<String> roleFilter, statusFilter;
    @FXML private ListView<Account> accountList;
    @FXML private ComboBox<Role> role;
    @FXML private CheckBox enabled;
    @FXML private ScrollPane accountDetail;
    @FXML private VBox activity;
    private ShellController shell;
    private List<Account> all = List.of();
    private long selection;
    private boolean resetting;

    void init(ShellController shell) {
        this.shell = shell;
        icon(addAccount, "add");
        icon(refreshAccounts, "refresh");
        refreshAccounts.setOnAction(e -> shell.refresh());
        addAccount.setOnAction(e -> new CredentialsDialog(shell, addAccount, this::created).show());
        role.getItems().setAll(Role.values());
        roleFilter.getItems().add("All roles");
        for (Role value : Role.values()) roleFilter.getItems().add(value.toString());
        statusFilter.getItems().addAll("All statuses", "Enabled", "Disabled");
        accountList.setPlaceholder(new Label("No matches. Try clearing filters."));
        accountList.setCellFactory(list -> new ListCell<>() {
            private final Label name = label("", "strong"), title = label("", "muted"), state = label("", "muted");
            private final VBox identity = new VBox(3, name, title);
            private final HBox row = new HBox(10, identity, state);
            {
                identity.setMinWidth(0);
                state.setMinWidth(Region.USE_PREF_SIZE);
                HBox.setHgrow(identity, Priority.ALWAYS);
                row.setAlignment(Pos.CENTER_LEFT);
            }
            @Override protected void updateItem(Account a, boolean empty) {
                super.updateItem(a, empty);
                if (empty || a == null) { setGraphic(null); setAccessibleText(null); return; }
                name.setText(a.username());
                title.setText(a.role().toString());
                state.setText(status(a));
                setAccessibleText(a + " " + status(a));
                setGraphic(row);
            }
        });
        accountList.getSelectionModel().selectedItemProperty().addListener((o,p,a) -> display(a));
        accountSearch.textProperty().addListener(o -> filter(null));
        roleFilter.valueProperty().addListener(o -> filter(null));
        statusFilter.valueProperty().addListener(o -> filter(null));
        role.valueProperty().addListener(o -> edits());
        enabled.selectedProperty().addListener(o -> edits());
        updateAccount.setOnAction(e -> apply());
        clear();
    }

    private static String status(Account a) { return a.enabled() ? "Enabled" : "Disabled"; }

    static List<Account> matches(List<Account> source, String search, String role, String state) {
        String key = search.strip().toLowerCase(Locale.ROOT);
        return source.stream().filter(a -> a.username().toLowerCase(Locale.ROOT).contains(key))
                .filter(a -> "All roles".equals(role) || a.role().toString().equals(role))
                .filter(a -> "All statuses".equals(state) || status(a).equals(state)).toList();
    }

    private Account selected() { return accountList.getSelectionModel().getSelectedItem(); }

    private void filter(String select) {
        if (resetting) return;
        FormFeedback.reset(notice);
        var rows = matches(all, accountSearch.getText(), roleFilter.getValue(), statusFilter.getValue());
        accountList.getSelectionModel().clearSelection();
        accountList.getItems().setAll(rows);
        accountCount.setText(rows.size() + " of " + all.size() + " accounts");
        var target = rows.stream().filter(a -> a.username().equals(select)).findFirst().orElse(null);
        if (target != null) {
            accountList.getSelectionModel().select(target);
            accountList.scrollTo(target);
        } else {
            display(null);
            accountList.scrollTo(0);
        }
    }

    @FXML private void resetFilters() { resetTo(null); }

    private void resetTo(String user) {
        resetting = true;
        accountSearch.clear();
        roleFilter.getSelectionModel().selectFirst();
        statusFilter.getSelectionModel().selectFirst();
        resetting = false;
        filter(user);
    }

    void clear() { all = List.of(); resetFilters(); }

    void configure() {
        if (!shell.admin()) { clear(); return; }
        all = shell.data().accounts();
        filter(selected() == null ? null : selected().username());
    }

    private void display(Account a) {
        long request = ++selection;
        activity.getChildren().clear();
        visible(accountDetail, a != null);
        visible(emptySelection, a == null);
        selectedName.setText(a == null ? "" : a.username());
        currentAccess.setText(a == null ? "" : a.role() + "   /   " + status(a));
        role.setValue(a == null ? null : a.role());
        enabled.setSelected(a != null && a.enabled());
        if (a == null) return;
        boolean self = a.username().equals(shell.session().username());
        visible(selfHint, self);
        role.setDisable(self);
        enabled.setDisable(self);
        edits();
        accountDetail.setVvalue(0);
        var session = shell.session();
        activity.getChildren().add(label("Loading…", "muted"));
        // Ignore a late response after a filter, selection change or sign-out.
        CompletableFuture.supplyAsync(() -> session.accountHistory(a.username()))
                .whenComplete((events, error) -> Platform.runLater(() -> {
                    if (request != selection || shell.session() != session) return;
                    activity.getChildren().clear();
                    if (error != null) activity.getChildren().add(label("Activity unavailable. Refresh to retry.", "error"));
                    else if (events.isEmpty()) activity.getChildren().add(label("No activity yet.", "muted"));
                    else for (String event : events) {
                        var row = label(event, "muted");
                        row.setWrapText(true);
                        activity.getChildren().add(row);
                    }
                }));
    }

    private void edits() {
        var a = selected();
        updateAccount.setDisable(a == null || role.isDisabled() || role.getValue() == null ||
                (a.role() == role.getValue() && a.enabled() == enabled.isSelected()));
        scope.setText(role.getValue() == null ? "" : switch (role.getValue()) {
            case ADMIN -> "Manages accounts, employee files, employment status and reports.";
            case OFFICER -> "Edits employee files and exports reports. Cannot manage access or employment status.";
            case REVIEWER -> "Views the active directory and report preview only. Cannot edit or export.";
        });
    }

    private void created(String user) {
        resetTo(user);
        FormFeedback.show(notice, "Account created for " + user + ".", null);
    }

    private void apply() {
        var target = selected();
        var access = role.getValue();
        boolean allow = enabled.isSelected();
        if (target == null || !shell.confirm("Change access for " + target.username() + "?",
                access + (allow ? "  /  Sign-in enabled" : "  /  Sign-in disabled"), "Apply")) return;
        var session = shell.session();
        shell.work(() -> session.updateAccount(target.username(), access, allow), data -> {
            shell.replace(data);
            if (selected() == null) resetTo(target.username());
            FormFeedback.show(notice, "Updated access for " + target.username() + ".", null);
        }, error -> FormFeedback.show(notice, error, role));
    }
}
