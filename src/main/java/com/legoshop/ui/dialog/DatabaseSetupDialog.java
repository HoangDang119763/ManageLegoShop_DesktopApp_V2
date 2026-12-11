package com.legoshop.ui.dialog;

import com.legoshop.util.AppMessages;

import com.legoshop.config.DatabaseConfigStore;
import com.legoshop.config.DatabaseConfigStore.DbSettings;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcon;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;

import java.net.URL;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * First-run / settings modal allowing clients to configure PostgreSQL connection
 * and optionally auto-create the database + schema + sample data.
 */
public final class DatabaseSetupDialog {

    private DatabaseSetupDialog() {
    }

    public static boolean showAndWait(Window owner) {
        AtomicBoolean saved = new AtomicBoolean(false);
        DbSettings current = DatabaseConfigStore.load();

        Stage stage = new Stage(StageStyle.TRANSPARENT);
        if (owner != null) {
            stage.initOwner(owner);
            stage.initModality(Modality.WINDOW_MODAL);
        }
        stage.setTitle(AppMessages.text("ui.databasesetupdialog.configuration.connection.database"));

        VBox shell = new VBox(0);
        shell.getStyleClass().addAll("root", "modal-shell");
        shell.setPrefWidth(520);

        // Header
        HBox header = new HBox(10);
        header.getStyleClass().add("modal-header");
        header.setAlignment(Pos.CENTER_LEFT);

        FontAwesomeIcon dbIcon = new FontAwesomeIcon();
        dbIcon.setGlyphName("DATABASE");
        dbIcon.setSize("1.35em");
        dbIcon.setFill(Color.web("#0D7377"));

        VBox titleBox = new VBox(2);
        Label titleLabel = new Label(AppMessages.text("ui.databasesetupdialog.configuration.connection.postgresql"));
        titleLabel.getStyleClass().add("modal-title");
        Label subtitleLabel = new Label(AppMessages.text("ui.databasesetupdialog.import.information.yes.number"));
        subtitleLabel.getStyleClass().add("page-subtitle");
        titleBox.getChildren().addAll(titleLabel, subtitleLabel);

        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);

        Button closeBtn = new Button();
        closeBtn.setMnemonicParsing(false);
        closeBtn.setFocusTraversable(false);
        closeBtn.getStyleClass().add("modal-close-btn");
        FontAwesomeIcon closeIcon = new FontAwesomeIcon();
        closeIcon.setGlyphName("CLOSE");
        closeIcon.setSize("1.1em");
        closeIcon.setFill(Color.web("#64748B"));
        closeBtn.setGraphic(closeIcon);
        closeBtn.setOnAction(e -> stage.close());

        header.getChildren().addAll(dbIcon, titleBox, headerSpacer, closeBtn);

        // Body form
        VBox body = new VBox(12);
        body.setPadding(new Insets(16, 20, 14, 20));

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        ColumnConstraints col1 = new ColumnConstraints();
        col1.setPercentWidth(68);
        ColumnConstraints col2 = new ColumnConstraints();
        col2.setPercentWidth(32);
        grid.getColumnConstraints().addAll(col1, col2);

        TextField txtHost = createInput(current.host(), "localhost");
        TextField txtPort = createInput(current.port(), "5432");
        TextField txtDb = createInput(current.database(), "lego_shop");
        TextField txtUser = createInput(current.username(), "postgres");
        PasswordField txtPass = new PasswordField();
        txtPass.setText(current.password());
        txtPass.setPromptText(AppMessages.text("ui.databasesetupdialog.import.password.postgresql"));
        txtPass.getStyleClass().add("app-input");
        txtPass.setMaxWidth(Double.MAX_VALUE);

        grid.add(labeled(AppMessages.text("ui.databasesetupdialog.host"), txtHost), 0, 0);
        grid.add(labeled(AppMessages.text("ui.databasesetupdialog.port"), txtPort), 1, 0);
        grid.add(labeled(AppMessages.text("ui.databasesetupdialog.name.database"), txtDb), 0, 1, 2, 1);
        grid.add(labeled(AppMessages.text("ui.databasesetupdialog.account.username"), txtUser), 0, 2);
        grid.add(labeled(AppMessages.text("ui.databasesetupdialog.password.password"), txtPass), 1, 2);

        CheckBox chkAutoCreate = new CheckBox(AppMessages.text("ui.databasesetupdialog.from.row.database.data.template"));
        chkAutoCreate.setSelected(true);
        chkAutoCreate.setWrapText(true);
        chkAutoCreate.setStyle("-fx-font-size: 12.5px; -fx-text-fill: #334155;");

        Label statusLabel = new Label();
        statusLabel.setWrapText(true);
        statusLabel.setVisible(false);
        statusLabel.setManaged(false);
        statusLabel.setStyle("-fx-font-size: 12.5px; -fx-font-weight: bold;");

        body.getChildren().addAll(grid, chkAutoCreate, statusLabel);
        VBox.setVgrow(body, Priority.ALWAYS);

        // Footer
        HBox footer = new HBox(10);
        footer.getStyleClass().add("modal-footer");
        footer.setAlignment(Pos.CENTER_RIGHT);

        Button btnTest = new Button(AppMessages.text("ui.databasesetupdialog.check.connection"));
        btnTest.setMnemonicParsing(false);
        btnTest.getStyleClass().addAll("btn", "btn-neutral");
        btnTest.setMinHeight(36);

        Button btnSave = new Button(AppMessages.text("ui.databasesetupdialog.save.start"));
        btnSave.setMnemonicParsing(false);
        btnSave.getStyleClass().addAll("btn", "btn-primary");
        btnSave.setMinHeight(36);

        footer.getChildren().addAll(btnTest, btnSave);

        shell.getChildren().addAll(header, body, footer);

        Runnable disableButtons = () -> {
            btnTest.setDisable(true);
            btnSave.setDisable(true);
        };
        Runnable enableButtons = () -> {
            btnTest.setDisable(false);
            btnSave.setDisable(false);
        };

        btnTest.setOnAction(e -> {
            DbSettings s = new DbSettings(txtHost.getText(), txtPort.getText(),
                    txtDb.getText(), txtUser.getText(), txtPass.getText());
            if (!s.isComplete()) {
                showStatus(statusLabel, AppMessages.text("ui.databasesetupdialog.please.information"), false);
                return;
            }
            disableButtons.run();
            showStatus(statusLabel, AppMessages.text("ui.databasesetupdialog.in.progress.check.connection"), true);
            new Thread(() -> {
                try {
                    DatabaseConfigStore.testConnection(s);
                    Platform.runLater(() -> {
                        showStatus(statusLabel, AppMessages.text("ui.databasesetupdialog.connection.success") + s.database() + "!", true);
                        enableButtons.run();
                    });
                } catch (Exception ex) {
                    Platform.runLater(() -> {
                        showStatus(statusLabel, AppMessages.text("ui.databasesetupdialog.no.connection") + ex.getMessage(), false);
                        enableButtons.run();
                    });
                }
            }, "db-test-thread").start();
        });

        btnSave.setOnAction(e -> {
            DbSettings s = new DbSettings(txtHost.getText(), txtPort.getText(),
                    txtDb.getText(), txtUser.getText(), txtPass.getText());
            if (!s.isComplete()) {
                showStatus(statusLabel, AppMessages.text("ui.databasesetupdialog.please.information"), false);
                return;
            }
            disableButtons.run();
            boolean autoCreate = chkAutoCreate.isSelected();
            showStatus(statusLabel, autoCreate
                    ? AppMessages.text("ui.databasesetupdialog.in.progress.check.initialize.database.save")
                    : AppMessages.text("ui.databasesetupdialog.in.progress.check.connection.save.configuration"), true);

            new Thread(() -> {
                try {
                    if (autoCreate) {
                        DatabaseConfigStore.ensureDatabaseAndSchema(s, true);
                    } else {
                        DatabaseConfigStore.testConnection(s);
                    }
                    DatabaseConfigStore.save(s);
                    Platform.runLater(() -> {
                        saved.set(true);
                        stage.close();
                    });
                } catch (Exception ex) {
                    Platform.runLater(() -> {
                        showStatus(statusLabel, AppMessages.text("ui.databasesetupdialog.error") + ex.getMessage(), false);
                        enableButtons.run();
                    });
                }
            }, "db-setup-thread").start();
        });

        Scene scene = new Scene(shell);
        scene.setFill(Color.TRANSPARENT);
        URL themeUrl = DatabaseSetupDialog.class.getResource("/css/theme.css");
        if (themeUrl != null) {
            scene.getStylesheets().add(themeUrl.toExternalForm());
        }
        com.legoshop.ui.UiUtils.gI().makeWindowDraggable(shell, stage);
        stage.setScene(scene);
        stage.sizeToScene();
        stage.centerOnScreen();
        stage.showAndWait();

        return saved.get();
    }

    private static TextField createInput(String value, String prompt) {
        TextField tf = new TextField(value != null ? value : "");
        tf.setPromptText(prompt);
        tf.getStyleClass().add("app-input");
        tf.setMaxWidth(Double.MAX_VALUE);
        return tf;
    }

    private static VBox labeled(String text, javafx.scene.Node control) {
        Label lbl = new Label(text);
        lbl.getStyleClass().add("modal-label");
        VBox box = new VBox(4, lbl, control);
        box.setFillWidth(true);
        return box;
    }

    private static void showStatus(Label label, String msg, boolean ok) {
        label.setText(msg);
        label.setStyle(ok
                ? "-fx-font-size: 12.5px; -fx-font-weight: bold; -fx-text-fill: #059669;"
                : "-fx-font-size: 12.5px; -fx-font-weight: bold; -fx-text-fill: #DC2626;");
        label.setVisible(true);
        label.setManaged(true);
        if (label.getScene() != null && label.getScene().getWindow() instanceof Stage s) {
            Platform.runLater(s::sizeToScene);
        }
    }
}
