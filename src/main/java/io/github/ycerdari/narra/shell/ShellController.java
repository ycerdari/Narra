package io.github.ycerdari.narra.shell;

import io.github.ycerdari.narra.demo.Employee;
import io.github.ycerdari.narra.demo.Workspace;
import io.github.ycerdari.narra.demo.Workspace.Issue;
import io.github.ycerdari.narra.people.EmployeeController;
import javafx.application.*;
import javafx.fxml.FXML;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.input.*;
import javafx.scene.layout.*;
import javafx.stage.*;

import java.util.List;
import java.util.prefs.Preferences;

import static io.github.ycerdari.narra.shell.Visuals.*;

public final class ShellController {
    public enum Theme { LIGHT, DARK, SYSTEM }
    private final Preferences prefs = Preferences.userNodeForPackage(ShellController.class);
    private final Preferences display = prefs.node("display");
    private Workspace data = new Workspace();
    private Stage stage;
    private Node current;
    private boolean dark;
    private Theme theme;

    @FXML private BorderPane frame;
    @FXML private HBox header, status, searchBar;
    @FXML private Button submitSearch;
    @FXML private VBox rail;
    @FXML private StackPane pages;
    @FXML private Parent today, people, reports, settings, welcome;
    @FXML private WelcomeController welcomeController;
    @FXML private TodayController todayController;
    @FXML private EmployeeController peopleController;
    @FXML private ReportsController reportsController;
    @FXML private SettingsController settingsController;
    @FXML private Label message;
    @FXML private TextField search;
    @FXML private ImageView mark;
    @FXML private Button todayNav, peopleNav, reportsNav, settingsNav, appearance, lock;

    public void start(Stage stage) {
        this.stage = stage;
        if (!javafx.scene.text.Font.getFamilies().contains("Segoe UI"))
            frame.setStyle("-fx-font-family: 'Noto Sans';");
        // Keep inactive pages sized to the workspace, so split panes retain their proportions.
        pages.getChildren().forEach(page -> page.setManaged(true));
        var shortWindow = javafx.css.PseudoClass.getPseudoClass("short-window");
        frame.heightProperty().addListener(o -> frame.pseudoClassStateChanged(shortWindow, frame.getHeight() < 670));
        installCaption();
        icon(todayNav, "today");
        icon(peopleNav, "people");
        icon(reportsNav, "reports");
        icon(settingsNav, "settings");
        icon(lock, "lock");
        icon(submitSearch, "search");
        todayController.init(this);
        peopleController.init(this);
        reportsController.init(this);
        welcomeController.init(this);
        settingsController.init(this);
        try {
            theme = Theme.valueOf(display.get("mode", "SYSTEM"));
        } catch (IllegalArgumentException e) {
            theme = Theme.SYSTEM;
        }
        setCompact(display.getBoolean("compact", false));
        applyTheme();
        Platform.getPreferences().colorSchemeProperty().addListener(o -> {
            if (theme == Theme.SYSTEM) applyTheme();
        });
        stage.getScene().getAccelerators().put(KeyCombination.keyCombination("Shortcut+K"), () -> {
            if (welcome.isVisible()) return;
            search.requestFocus();
            search.selectAll();
        });
        stage.getScene().getAccelerators().put(KeyCombination.keyCombination("Shortcut+S"), () -> {
            if (!welcome.isVisible() && current == people) peopleController.saveIfEditing();
        });
        stage.setOnCloseRequest(e -> {
            if (peopleController.dirty() && !allowDiscard()) e.consume();
        });
        showWelcome();
    }

    // Keep the preview API isolated. The same FXML row works below a standard native caption.
    @SuppressWarnings("deprecation")
    private void installCaption() {
        if (System.getProperty("os.name").startsWith("Windows")
                && Platform.isSupported(ConditionalFeature.EXTENDED_WINDOW)
                && !Boolean.getBoolean("narra.nativeTitleBar")) {
            stage.initStyle(StageStyle.EXTENDED);
            frame.setTop(null);
            var bar = new HeaderBar();
            bar.setCenter(header);
            bar.getStyleClass().add("caption");
            HeaderBar.setDragType(header, HeaderDragType.DRAGGABLE);
            for (Node item : header.getChildren()) {
                if (item != searchBar && item != appearance && item != lock)
                    HeaderBar.setDragType(item, HeaderDragType.DRAGGABLE_SUBTREE);
            }
            frame.setTop(bar);
        }
    }

    public Workspace data() { return data; }
    public void message(String text) { message.setText(text); }

    @FXML private void lockSession() { lock(); }
    void lock() {
        welcomeController.locked();
        showWelcome();
    }

    private void showWelcome() {
        search.clear();
        for (Node n : List.of(rail, searchBar, lock, status)) visible(n, false);
        for (var page : pages.getChildren()) page.setVisible(page == welcome);
    }

    void enter() {
        for (Node n : List.of(rail, searchBar, lock, status)) visible(n, true);
        welcome.setVisible(false);
        if (current == null) showToday();
        else current.setVisible(true);
    }

    @FXML private void toggleTheme() { chooseTheme(dark ? Theme.LIGHT : Theme.DARK); }

    void chooseTheme(Theme mode) {
        theme = mode;
        display.put("mode", theme.name());
        applyTheme();
    }

    private void applyTheme() {
        dark = theme == Theme.DARK || (theme == Theme.SYSTEM
                && Platform.getPreferences().getColorScheme() == ColorScheme.DARK);
        var styles = frame.getStylesheets();
        styles.removeIf(s -> s.endsWith("/light.css") || s.endsWith("/dark.css"));
        styles.add(getClass().getResource("/io/github/ycerdari/narra/styles/" + (dark ? "dark" : "light") + ".css").toExternalForm());
        stage.getIcons().setAll(icon(dark));
        wordmark(mark, dark);
        icon(appearance, dark ? "sun" : "moon");
        appearance.setTooltip(new Tooltip(dark ? "Switch to light mode" : "Switch to dark mode"));
        welcomeController.theme(dark);
        peopleController.theme(dark);
        todayController.theme(dark);
        settingsController.select(theme);
    }

    void setCompact(boolean compact) {
        frame.getStyleClass().remove("compact");
        if (compact) frame.getStyleClass().add("compact");
        display.putBoolean("compact", compact);
        settingsController.compact(compact);
    }

    private boolean navigate(Node next, Button active) {
        if (peopleController.dirty() && !allowDiscard()) return false;
        peopleController.closeEditor();
        current = next;
        for (var page : pages.getChildren()) page.setVisible(page == next);
        selected(active, todayNav, peopleNav, reportsNav, settingsNav);
        message("Sample changes last until you quit.");
        return true;
    }

    @FXML public void showToday() {
        if (navigate(today, todayNav)) todayController.showPending();
    }
    @FXML private void showPeople() {
        if (navigate(people, peopleNav)) peopleController.refresh();
    }
    @FXML public void showReports() {
        if (navigate(reports, reportsNav)) reportsController.refresh();
    }
    @FXML private void showSettings() { navigate(settings, settingsNav); }

    @FXML private void searchPeople() {
        if (!navigate(people, peopleNav)) return;
        peopleController.find(search.getText().strip());
        search.clear();
    }
    void open(Employee employee, Issue task, boolean history) {
        if (navigate(people, peopleNav)) peopleController.open(employee, task, history);
    }
    void newFile() {
        if (navigate(people, peopleNav)) peopleController.add();
    }
    public void savedTask(Employee saved, Issue issue) {
        if (navigate(today, todayNav)) todayController.completed(saved, issue);
    }

    void reset() {
        if (confirm("Reset sample records?", "This clears all edits in this session. Appearance settings stay in place.", "Reset records")) {
            data = new Workspace();
            peopleController.reset();
            reportsController.clear();
            showToday();
        }
    }
    public boolean allowDiscard() {
        return confirm("Discard unsaved changes?", "Choose Cancel to continue editing this record.", "Discard changes");
    }
    public boolean confirm(String title, String text, String action) {
        var ok = new ButtonType(action, ButtonBar.ButtonData.OK_DONE);
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, text, ok, ButtonType.CANCEL);
        alert.initOwner(stage);
        alert.setTitle("Narra");
        alert.setHeaderText(title);
        alert.getDialogPane().getStylesheets().setAll(frame.getStylesheets());
        ((Button) alert.getDialogPane().lookupButton(ok)).setDefaultButton(false);
        ((Button) alert.getDialogPane().lookupButton(ButtonType.CANCEL)).setDefaultButton(true);
        return alert.showAndWait().orElse(ButtonType.CANCEL) == ok;
    }
}
