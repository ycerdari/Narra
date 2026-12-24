package io.github.ycerdari.narra.shell;

import io.github.ycerdari.narra.domain.Employee;
import io.github.ycerdari.narra.domain.Workspace;
import io.github.ycerdari.narra.domain.Workspace.Issue;
import io.github.ycerdari.narra.people.EmployeeController;
import javafx.application.*;
import javafx.fxml.FXML;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.image.ImageView;
import javafx.scene.input.*;
import javafx.scene.layout.*;
import javafx.stage.*;

import io.github.ycerdari.narra.pilot.Pilot;
import io.github.ycerdari.narra.pilot.Session;
import io.github.ycerdari.narra.domain.Workspace.Role;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.List;
import java.util.Properties;
import java.util.prefs.Preferences;

import static io.github.ycerdari.narra.shell.Visuals.*;

public final class ShellController {
    public enum Theme { LIGHT, DARK, SYSTEM }
    private final Preferences prefs = Preferences.userNodeForPackage(ShellController.class);
    private final Preferences display = prefs.node("display");
    private Workspace data = Workspace.empty();
    private Session session;
    private Supplier<Pilot> connection;
    @FXML private Label operator, company;
    @FXML private Separator companyLine;
    void reduceMotion(boolean reduce){
        Visuals.motion=!reduce;
        display.putBoolean("reduceMotion",reduce);
    }
    boolean kiosk;
    private Stage stage;
    private final TimeView clock=new TimeView(this);
    @FXML private Button timeNav, schedulesNav;
    boolean isDark(){return dark;}
    void time(String page){
        if(!reviewer()&&navigate(clock,page.equals("Roster")||page.equals("Shifts")?schedulesNav:timeNav))clock.show(page);
    }
    @FXML private void attendance(){time("Daily");}
    @FXML private void schedules(){time("Roster");}
    private Node current;
    private boolean dark;
    private Theme theme;

    @FXML private BorderPane frame;
    @FXML private HBox header, status, searchBar;
    @FXML private Button submitSearch;
    @FXML private VBox rail;
    @FXML private StackPane pages;
    @FXML private Parent today, people, reports, accounts, settings, welcome;
    @FXML private WelcomeController welcomeController;
    @FXML private TodayController todayController;
    @FXML private EmployeeController peopleController;
    @FXML private ReportsController reportsController;
    @FXML private SettingsController settingsController;
    @FXML private AccountsController accountsController;
    @FXML private Label message;
    @FXML private TextField search;
    @FXML private ImageView mark;
    @FXML private Button todayNav, peopleNav, reportsNav, accountsNav, settingsNav, appearance, lock;

    public void start(Stage stage, Supplier<Pilot> connection) {
        this.connection = connection;
        this.stage = stage;
        if (!javafx.scene.text.Font.getFamilies().contains("Segoe UI"))
            frame.setStyle("-fx-font-family: 'Noto Sans';");
        // Keep inactive pages sized to the workspace, so split panes retain their proportions.
        pages.getChildren().forEach(page -> page.setManaged(true));
        var shortWindow = javafx.css.PseudoClass.getPseudoClass("short-window");
        frame.heightProperty().addListener(o -> frame.pseudoClassStateChanged(shortWindow, frame.getHeight() < 670));
        installCaption();
        var idle=new javafx.animation.PauseTransition(javafx.util.Duration.minutes(15));
        idle.setOnFinished(e->{
            if(session==null)return;
            if(frame.isDisabled()||kiosk){idle.playFromStart();return;}
            signOut("Locked after 15 minutes without activity. Unsaved changes were discarded.");
        });
        stage.getScene().addEventFilter(InputEvent.ANY,e->idle.playFromStart());
        frame.disabledProperty().addListener(o->idle.playFromStart());
        stage.setOnHidden(e->idle.stop());
        pages.getChildren().add(clock);
        clock.setVisible(false);
        icon(timeNav,"time");
        icon(schedulesNav,"schedule");
        icon(todayNav, "today");
        icon(peopleNav, "people");
        icon(reportsNav, "reports");
        icon(accountsNav, "accounts");
        icon(settingsNav, "settings");
        icon(lock, "lock");
        icon(submitSearch, "search");
        todayController.init(this);
        peopleController.init(this);
        reportsController.init(this);
        welcomeController.init(this);
        Visuals.motion=!display.getBoolean("reduceMotion",false);
        settingsController.init(this);
        accountsController.init(this);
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
            if (welcome.isVisible() || frame.isDisabled()) return;
            search.requestFocus();
            search.selectAll();
        });
        stage.getScene().getAccelerators().put(KeyCombination.keyCombination("Shortcut+S"), () -> {
            if (!frame.isDisabled() && !welcome.isVisible() && current == people) peopleController.saveIfEditing();
        });
        stage.setOnCloseRequest(e -> {
            if (frame.isDisabled() || (peopleController.dirty() && !allowDiscard())) e.consume();
            else if (session != null) session.close();
        });
        showWelcome();
    }

    // Windows can support extended windows even when JavaFX 25 forbids the preview API.
    static boolean wantsExtendedCaption(Properties properties) {
        return properties.getProperty("os.name", "").startsWith("Windows")
                && Boolean.parseBoolean(properties.getProperty("javafx.enablePreview"))
                && !Boolean.parseBoolean(properties.getProperty("narra.nativeTitleBar"));
    }

    @SuppressWarnings("deprecation")
    private void installCaption() {
        if (wantsExtendedCaption(System.getProperties())
                && Platform.isSupported(ConditionalFeature.EXTENDED_WINDOW)) {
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
    private SaveDialog activeDialog;
    public void activeDialog(SaveDialog dialog) { activeDialog = dialog; }

    public void message(String text) {
        message.getStyleClass().removeAll("error", "accent");
        message.setText(text);
        message.setTooltip(new Tooltip(text));
    }

    public void success(String text) { message(text); message.getStyleClass().add("accent"); }
    public void failure(String text) { message(text); message.getStyleClass().add("error"); }

    @FXML private void lockSession() { lock(); }
    void lock() {
        if (peopleController.dirty() && !allowDiscard()) return;
        signOut("Workspace locked. Sign in to continue.");
    }

    private void signOut(String reason) {
        if (activeDialog != null) activeDialog.expire();
        if (session != null) session.close();
        session = null;
        clock.clear();
        current = null;
        data = Workspace.empty();
        peopleController.closeEditor();
        peopleController.reset();
        todayController.showPending();
        reportsController.clear();
        settingsController.clear();
        accountsController.clear();
        visible(accountsNav, false);
        operator.setText("Signed out");
        showWelcome();
        welcomeController.reset(reason);
    }

    public boolean reviewer() { return session == null || session.role() == Role.REVIEWER; }
    public boolean admin() { return session != null && session.role() == Role.ADMIN; }
    public Session session() { return session; }

    public <T> void work(Supplier<T> operation, Consumer<T> complete, Consumer<String> error) {
        if (frame.isDisabled()) return;
        frame.setDisable(true);
        frame.setCursor(Cursor.WAIT);
        CompletableFuture.supplyAsync(operation).whenComplete((result, problem) -> Platform.runLater(() -> {
            frame.setDisable(false);
            frame.setCursor(Cursor.DEFAULT);
            if (problem == null) {
                complete.accept(result);
                return;
            }
            Throwable cause = problem.getCause() == null ? problem : problem.getCause();
            if (cause instanceof Pilot.Expired) signOut(cause.getMessage());
            else if (cause instanceof IllegalArgumentException || cause instanceof IllegalStateException
                    || cause instanceof SecurityException) error.accept(cause.getMessage());
            else error.accept("Could not finish the operation. Refresh before trying again.");
        }));
    }

    private record Login(Session session, Workspace workspace) {}

    void signIn(String user, String password, String token) {
        work(() -> {
            var pilot = connection.get();
            if (token != null) pilot.bootstrap(user, password, token);
            var active = pilot.signIn(user, password);
            return new Login(active, active.load());
        }, login -> {
            session = login.session();
            welcomeController.reset("");
            operator.setText(session.username() + "   /   " + session.role());
            visible(timeNav,!reviewer());
            visible(schedulesNav,!reviewer());
            visible(todayNav, !reviewer());
            visible(accountsNav, admin());
            replace(login.workspace());
            enter();
        }, welcomeController::failed);
    }

    public void replace(Workspace fresh) {
        data = fresh;
        peopleController.configure();
        reportsController.configure();
        settingsController.configure();
        accountsController.configure();
    }

    public void refresh() {
        if (peopleController.dirty() && !allowDiscard()) return;
        peopleController.closeEditor();
        work(session::load, fresh -> {
            replace(fresh);
            if (current == today) todayController.refresh();
            if (current == people) peopleController.refresh();
            if (current == reports) reportsController.refresh();
            message("Refreshed from local MariaDB.");
        }, this::failure);
    }

    private void showWelcome() {
        search.clear();
        for (Node n : List.of(rail, searchBar, lock, status,company,companyLine)) visible(n, false);
        for (var page : pages.getChildren()) page.setVisible(page == welcome);
        reveal(welcome);
    }

    void enter() {
        for (Node n : List.of(rail, searchBar, lock, status,company,companyLine)) visible(n, true);
        welcome.setVisible(false);
        peopleController.reset();
        reportsController.clear();
        if (reviewer()) showPeople();
        else if (admin() && data.people().isEmpty()) navigate(settings, settingsNav);
        else showToday();
    }

    @FXML private void toggleTheme() { chooseTheme(dark ? Theme.LIGHT : Theme.DARK); }

    void chooseTheme(Theme mode) {
        theme = mode;
        display.put("mode", theme.name());
        applyTheme();
        reveal(pages);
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
        reveal(next);
        selected(active, timeNav,schedulesNav,todayNav, peopleNav, reportsNav, accountsNav, settingsNav);
        message("Local workspace");
        return true;
    }

    @FXML public void showToday() {
        if (!reviewer() && navigate(today, todayNav)) todayController.showPending();
    }
    @FXML private void showPeople() {
        if (navigate(people, peopleNav)) peopleController.refresh();
    }
    @FXML public void showReports() {
        if (navigate(reports, reportsNav)) reportsController.refresh();
    }
    @FXML void showAccounts() {
        if (session != null && admin() && navigate(accounts, accountsNav)) refresh();
    }
    @FXML private void showSettings() { if (navigate(settings, settingsNav)) refresh(); }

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
