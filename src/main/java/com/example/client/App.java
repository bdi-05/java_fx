package com.example.client;

import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import javafx.scene.Node;

import java.util.Optional;

public class App extends Application {

    private final BookApi api = new BookApi();
    private final ObservableList<Book> data = FXCollections.observableArrayList();
    private final TableView<Book> table = new TableView<>(data);

    // “Локальная” сессия JavaFX (для интерфейса)
    private Session session;

    // Кнопки нужны как поля, чтобы можно было скрывать/показывать
    private Button refreshBtn;
    private Button addBtn;
    private Button editBtn;
    private Button delBtn;

    @Override
    public void start(Stage stage) {
        // 1) Логин-диалог
        Optional<Session> s = loginDialog();
        if (s.isEmpty()) {
            // Если нажали Cancel — просто выходим
            stage.close();
            return;
        }
        session = s.get();

        // 2) Таблица
        TableColumn<Book, Long> cId = new TableColumn<>("ID");
        cId.setCellValueFactory(new PropertyValueFactory<>("id"));

        TableColumn<Book, String> cTitle = new TableColumn<>("Title");
        cTitle.setCellValueFactory(new PropertyValueFactory<>("title"));

        TableColumn<Book, String> cAuthor = new TableColumn<>("Author");
        cAuthor.setCellValueFactory(new PropertyValueFactory<>("author"));

        TableColumn<Book, Integer> cYear = new TableColumn<>("Year");
        cYear.setCellValueFactory(new PropertyValueFactory<>("year"));

        table.getColumns().setAll(cId, cTitle, cAuthor, cYear);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        // 3) Кнопки
        refreshBtn = new Button("Refresh");
        refreshBtn.getStyleClass().add("btn");
        refreshBtn.setOnAction(e -> safeRun(this::load));

        addBtn = new Button("Add");
        addBtn.getStyleClass().addAll("btn", "btn-primary");
        addBtn.setOnAction(e -> safeRun(this::addBook));

        editBtn = new Button("Edit");
        editBtn.getStyleClass().add("btn");
        editBtn.setOnAction(e -> safeRun(this::editSelected));

        delBtn = new Button("Delete");
        delBtn.getStyleClass().addAll("btn", "btn-danger");
        delBtn.setOnAction(e -> safeRun(this::deleteSelected));

        // 4) Верхняя панель: инфа о пользователе + кнопка “Сменить пользователя”
        Label who = new Label("Вы вошли как: " + session.username + " (" + session.role + ")");
        who.getStyleClass().add("who");

        Button relogin = new Button("Сменить пользователя");
        relogin.getStyleClass().add("btn");
        relogin.setOnAction(e -> {
            Optional<Session> ns = loginDialog();
            ns.ifPresent(newSession -> {
                session = newSession;
                who.setText("Вы вошли как: " + session.username + " (" + session.role + ")");
                applyRoleUi();
            });
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox topBar = new HBox(10, who, spacer, relogin);
        topBar.getStyleClass().add("topbar");

        // 5) Панель кнопок CRUD
        HBox buttons = new HBox(10, refreshBtn, addBtn, editBtn, delBtn);
        buttons.getStyleClass().add("toolbar");

        Label footer = new Label("REST API: /api/books (localhost:8080)");
        footer.getStyleClass().add("footer");

        VBox root = new VBox(12, topBar, buttons, table, footer);
        root.setPadding(new Insets(12));
        root.getStyleClass().add("root");

        Scene scene = new Scene(root, 860, 540);
        var cssUrl = getClass().getResource("/style.css");
        if (cssUrl != null) scene.getStylesheets().add(cssUrl.toExternalForm());

        stage.setTitle("Library Client (JavaFX)");
        stage.setScene(scene);
        stage.show();

        // Применяем роль: USER скрываем кнопки
        applyRoleUi();

        safeRun(this::load);
    }

    private void applyRoleUi() {
        boolean isAdmin = "ADMIN".equalsIgnoreCase(session.role);

        // USER может только смотреть и обновлять список
        addBtn.setVisible(isAdmin);
        addBtn.setManaged(isAdmin);

        editBtn.setVisible(isAdmin);
        editBtn.setManaged(isAdmin);

        delBtn.setVisible(isAdmin);
        delBtn.setManaged(isAdmin);
    }

    private void load() throws Exception {
        data.setAll(api.getAll());
    }

    private void addBook() throws Exception {
        Book b = bookDialog(null);
        if (b != null) {
            api.create(b);
            load();
        }
    }

    private void editSelected() throws Exception {
        Book sel = table.getSelectionModel().getSelectedItem();
        if (sel == null) { alert("Выбери книгу в таблице"); return; }

        Book edited = bookDialog(new Book(sel.getId(), sel.getTitle(), sel.getAuthor(), sel.getYear()));
        if (edited != null) {
            api.update(sel.getId(), edited);
            load();
        }
    }

    private void deleteSelected() throws Exception {
        Book sel = table.getSelectionModel().getSelectedItem();
        if (sel == null) { alert("Выбери книгу в таблице"); return; }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Удалить книгу \"" + sel.getTitle() + "\"?",
                ButtonType.YES, ButtonType.NO);
        confirm.setHeaderText("Подтверждение");

        if (confirm.showAndWait().orElse(ButtonType.NO) == ButtonType.YES) {
            api.delete(sel.getId());
            load();
        }
    }

    private Book bookDialog(Book initial) {
        Dialog<Book> dialog = new Dialog<>();
        dialog.setTitle(initial == null ? "Add book" : "Edit book");

        TextField title = new TextField(initial == null ? "" : initial.getTitle());
        TextField author = new TextField(initial == null ? "" : initial.getAuthor());
        TextField year = new TextField(initial == null || initial.getYear() == null ? "" : String.valueOf(initial.getYear()));

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(10));
        grid.addRow(0, new Label("Title:"), title);
        grid.addRow(1, new Label("Author:"), author);
        grid.addRow(2, new Label("Year:"), year);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        dialog.setResultConverter(bt -> {
            if (bt != ButtonType.OK) return null;

            String t = title.getText().trim();
            String a = author.getText().trim();
            if (t.isBlank() || a.isBlank()) return null;

            Integer y = null;
            if (!year.getText().trim().isBlank()) {
                y = Integer.valueOf(year.getText().trim());
            }
            return new Book(null, t, a, y);
        });

        return dialog.showAndWait().orElse(null);
    }

    private Optional<Session> loginDialog() {
        Dialog<Session> dialog = new Dialog<>();
        dialog.setTitle("Вход");

        ButtonType loginType = new ButtonType("Войти", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(loginType, ButtonType.CANCEL);

        TextField username = new TextField();
        username.setPromptText("username");

        PasswordField password = new PasswordField();
        password.setPromptText("password");

        ComboBox<String> role = new ComboBox<>();
        role.getItems().addAll("USER", "ADMIN");
        role.getSelectionModel().selectFirst();

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(12));
        grid.addRow(0, new Label("Логин:"), username);
        grid.addRow(1, new Label("Пароль:"), password);
        grid.addRow(2, new Label("Роль:"), role);

        dialog.getDialogPane().setContent(grid);

        // простая валидация: нельзя пустое
        Node loginBtn = dialog.getDialogPane().lookupButton(loginType);
        loginBtn.setDisable(true);

        username.textProperty().addListener((obs, o, n) ->
                loginBtn.setDisable(n == null || n.trim().isEmpty() || password.getText().trim().isEmpty()));

        password.textProperty().addListener((obs, o, n) ->
                loginBtn.setDisable(username.getText().trim().isEmpty() || n == null || n.trim().isEmpty()));

        dialog.setResultConverter(bt -> {
            if (bt != loginType) return null;
            return new Session(username.getText().trim(), password.getText(), role.getValue());
        });

        return dialog.showAndWait();
    }

    private void alert(String msg) {
        Alert a = new Alert(Alert.AlertType.INFORMATION, msg, ButtonType.OK);
        a.setHeaderText(null);
        a.showAndWait();
    }

    private void safeRun(ThrowingRunnable r) {
        try { r.run(); }
        catch (Exception ex) {
            ex.printStackTrace();
            alert("Ошибка: " + (ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage()));
        }
    }

    @FunctionalInterface
    interface ThrowingRunnable { void run() throws Exception; }

    private static class Session {
        final String username;
        final String password; // сейчас не используется (по твоей просьбе "чтобы было")
        final String role;

        Session(String username, String password, String role) {
            this.username = username;
            this.password = password;
            this.role = role;
        }
    }

    public static void main(String[] args) {
        launch();
    }
}