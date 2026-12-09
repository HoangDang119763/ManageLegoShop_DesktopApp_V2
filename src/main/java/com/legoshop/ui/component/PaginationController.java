package com.legoshop.ui.component;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

import java.util.function.Consumer;

@Slf4j
public class PaginationController {

    @FXML
    private Button btnPrev;
    @FXML
    private Button btnNext;
    @FXML
    private HBox pageButtonsBox;
    @FXML
    private TextField txtJumpPage;
    @FXML
    private Label lblTotalPages;
    @FXML
    private ComboBox<String> cbPageSize;

    private static final String AUTO_OPTION = "Auto";
    private int pageCount = 1;
    private int currentPage = 0; // 0-based
    private int autoPageSize = 15;
    private int currentPageSize = 15;
    private boolean updatingPageSize = false;

    @Setter
    private Consumer<Integer> onPageChanged;

    @FXML
    public void initialize() {
        setupNumericFilter();
        setupNavButtons();
        setupTextFieldListener();
        setupPageSizeCombo();
        render();
    }

    private void setupNumericFilter() {
        txtJumpPage.setTextFormatter(new TextFormatter<>(change -> {
            if (change.getControlNewText().matches("\\d*")) {
                return change;
            }
            return null;
        }));

        txtJumpPage.textProperty().addListener((obs, old, newVal) -> {
            if (!newVal.isEmpty()) {
                txtJumpPage.setStyle("");
                txtJumpPage.setPromptText("");
            }
        });
    }

    private void setupNavButtons() {
        btnPrev.setOnAction(e -> {
            if (currentPage > 0) {
                goToPage(currentPage - 1, true);
            }
        });
        btnNext.setOnAction(e -> {
            if (currentPage < pageCount - 1) {
                goToPage(currentPage + 1, true);
            }
        });
    }

    private void setupTextFieldListener() {
        txtJumpPage.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                handleJumpToPage();
                if (txtJumpPage.getParent() != null) {
                    txtJumpPage.getParent().requestFocus();
                }
            }
        });
    }

    private void setupPageSizeCombo() {
        if (cbPageSize == null) {
            return;
        }
        updatingPageSize = true;
        cbPageSize.getItems().setAll(AUTO_OPTION, "10", "20", "50");
        cbPageSize.getSelectionModel().selectFirst();
        updatingPageSize = false;

        cbPageSize.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (updatingPageSize || newVal == null || newVal.equals(oldVal)) {
                return;
            }
            if (AUTO_OPTION.equals(newVal)) {
                currentPageSize = autoPageSize;
            } else {
                try {
                    currentPageSize = Integer.parseInt(newVal);
                } catch (NumberFormatException ignored) {
                    currentPageSize = autoPageSize;
                }
            }
            currentPage = 0;
            render();
            if (onPageChanged != null) {
                onPageChanged.accept(0);
            }
        });
    }

    private void handleJumpToPage() {
        String input = txtJumpPage.getText().trim();
        if (input.isEmpty()) {
            return;
        }
        try {
            int pageNumber = Integer.parseInt(input);
            if (pageNumber < 1 || pageNumber > pageCount) {
                markTextFieldError("1-" + pageCount);
                return;
            }
            goToPage(pageNumber - 1, true);
        } catch (NumberFormatException e) {
            markTextFieldError("!");
        }
    }

    private void markTextFieldError(String errorMessage) {
        txtJumpPage.setStyle("-fx-border-color: #DC2626; -fx-border-width: 1.5;");
        txtJumpPage.setText("");
        txtJumpPage.setPromptText(errorMessage);
    }

    private void goToPage(int targetIndex, boolean notify) {
        int clamped = Math.max(0, Math.min(targetIndex, pageCount - 1));
        boolean changed = clamped != currentPage;
        currentPage = clamped;
        render();
        if (notify && changed && onPageChanged != null) {
            onPageChanged.accept(currentPage);
        }
    }

    private void render() {
        if (pageButtonsBox == null) {
            return;
        }
        pageButtonsBox.getChildren().clear();

        int currentOneBased = currentPage + 1;
        if (pageCount <= 5) {
            for (int p = 1; p <= pageCount; p++) {
                pageButtonsBox.getChildren().add(createPageButton(p));
            }
        } else {
            // Always show 2 first pages ... [current if in middle] ... 2 last pages
            pageButtonsBox.getChildren().add(createPageButton(1));
            pageButtonsBox.getChildren().add(createPageButton(2));

            if (currentOneBased > 2 && currentOneBased < pageCount - 1) {
                if (currentOneBased > 3) {
                    pageButtonsBox.getChildren().add(createEllipsis());
                }
                pageButtonsBox.getChildren().add(createPageButton(currentOneBased));
                if (currentOneBased < pageCount - 2) {
                    pageButtonsBox.getChildren().add(createEllipsis());
                }
            } else {
                pageButtonsBox.getChildren().add(createEllipsis());
            }

            pageButtonsBox.getChildren().add(createPageButton(pageCount - 1));
            pageButtonsBox.getChildren().add(createPageButton(pageCount));
        }

        btnPrev.setDisable(currentPage <= 0);
        btnNext.setDisable(currentPage >= pageCount - 1);
        txtJumpPage.setText(String.valueOf(currentOneBased));
        txtJumpPage.setStyle("");
        if (lblTotalPages != null) {
            lblTotalPages.setText("/ " + String.format("%,d", pageCount) + " trang");
        }
    }

    private Button createPageButton(int pageNumber) {
        Button btn = new Button(String.valueOf(pageNumber));
        btn.setMnemonicParsing(false);
        btn.setFocusTraversable(false);
        btn.getStyleClass().add("page-num-btn");
        if (pageNumber == currentPage + 1) {
            btn.getStyleClass().add("page-num-btn-active");
        }
        btn.setOnAction(e -> goToPage(pageNumber - 1, true));
        return btn;
    }

    private Label createEllipsis() {
        Label lbl = new Label("...");
        lbl.getStyleClass().add("page-ellipsis");
        return lbl;
    }

    // ==================== PUBLIC METHODS ====================

    public void init(int totalItems, int pageSize, Consumer<Integer> callback) {
        if (pageSize > 0) {
            this.autoPageSize = pageSize;
            if (cbPageSize == null || AUTO_OPTION.equals(cbPageSize.getValue())) {
                this.currentPageSize = pageSize;
            }
        }
        int effectiveSize = getPageSize();
        int pages = effectiveSize > 0 ? (int) Math.ceil((double) totalItems / effectiveSize) : 1;
        this.pageCount = Math.max(pages, 1);
        this.currentPage = Math.min(this.currentPage, this.pageCount - 1);
        this.onPageChanged = callback;
        render();
    }

    public int getPageSize() {
        return currentPageSize > 0 ? currentPageSize : autoPageSize;
    }

    public void setPageCount(int pageCount) {
        this.pageCount = Math.max(pageCount, 1);
        if (this.currentPage >= this.pageCount) {
            this.currentPage = this.pageCount - 1;
        }
        render();
    }

    public int getCurrentPage() {
        return currentPage;
    }

    public void setCurrentPage(int index) {
        goToPage(index, true);
    }
}
