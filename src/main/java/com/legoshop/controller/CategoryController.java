package com.legoshop.controller;

import com.legoshop.ui.component.ConfirmedAction;
import com.legoshop.ui.component.PagedTableSupport;
import com.legoshop.ui.component.PaginationController;
import com.legoshop.ui.component.RowActionCell;
import com.legoshop.ui.component.SearchField;
import com.legoshop.ui.component.StatusBadgeCell;

import com.legoshop.service.CategoryService;
import com.legoshop.service.StatusService;
import com.legoshop.dto.CategoryDisplayDTO;
import com.legoshop.dto.StatusDTO;
import com.legoshop.enums.PermissionKey;
import com.legoshop.enums.StatusType;
import com.legoshop.controller.ScreenController;
import com.legoshop.security.SessionManagerService;
import com.legoshop.util.AppMessages;
import com.legoshop.ui.dialog.ModalBuilder;
import com.legoshop.ui.notification.NotificationUtils;
import com.legoshop.ui.task.TaskUtil;
import com.legoshop.ui.UiUtils;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;

@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
public class CategoryController implements ScreenController {
    @FXML
    private TableView<CategoryDisplayDTO> tblCategory;
    @FXML
    private TableColumn<CategoryDisplayDTO, Integer> tlb_col_id;
    @FXML
    private TableColumn<CategoryDisplayDTO, String> tlb_col_name;
    @FXML
    private TableColumn<CategoryDisplayDTO, String> tlb_col_status;
    @FXML
    private TableColumn<CategoryDisplayDTO, Void> tlb_col_actions;
    @FXML
    private SearchField searchField;
    @FXML
    private Button addBtn, refreshBtn, btnCategoryTemplate, btnCategoryImport, btnCategoryExport;
    private TextField txtSearch;
    private boolean canEditCategory;
    private boolean canDeleteCategory;
    @FXML
    private ComboBox<StatusDTO> cbStatusFilter;
    @FXML
    private ComboBox<String> cbSearchBy;
    @FXML
    private ComboBox<String> cbUsageFilter;
    @FXML
    private DatePicker dpCreatedFrom;
    @FXML
    private DatePicker dpCreatedTo;
    @FXML
    private AnchorPane mainContent;
    @FXML
    private PaginationController paginationController;
    @FXML
    private StackPane loadingOverlay;

    private CategoryDisplayDTO selectedCategory;
    private final CategoryService categoryService;
    private SessionManagerService session;
    private PagedTableSupport<CategoryDisplayDTO> pagedTable;
    private final int PAGE_SIZE = 15;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    // =====================
    // 1️⃣ LIFECYCLE & INITIALIZATION
    // =====================
    @FXML
    public void initialize() {
        txtSearch = searchField.getTextField();
        session = SessionManagerService.getInstance();

        tblCategory.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        Platform.runLater(() -> tblCategory.getSelectionModel().clearSelection());

        hideButtonWithoutPermission();
        loadComboBox();
        loadTable();
        pagedTable = new PagedTableSupport<>(tblCategory, paginationController, loadingOverlay,
                PAGE_SIZE, PermissionKey.CATEGORY_LIST_VIEW,
                (kw, statusId, page, size) -> categoryService.filterCategoriesPagedForManageDisplay(
                        kw, statusId, resolveSearchBy(), resolveUsageFilter(),
                        dpCreatedFrom != null ? dpCreatedFrom.getValue() : null,
                        dpCreatedTo != null ? dpCreatedTo.getValue() : null,
                        page, size));
        pagedTable.bindFilters(txtSearch, cbStatusFilter);
        setupListeners();
        applyFilters();
    }

    // =====================
    // 2️⃣ UI SETUP
    // =====================
    @Override
    public void loadTable() {
        tlb_col_id.setCellValueFactory(new PropertyValueFactory<>("id"));
        tlb_col_name.setCellValueFactory(new PropertyValueFactory<>("name"));
        tlb_col_status.setCellValueFactory(new PropertyValueFactory<>("statusDescription"));
        tlb_col_status.setCellFactory(StatusBadgeCell.forStatus());

        RowActionCell.Builder<CategoryDisplayDTO> actions = RowActionCell.<CategoryDisplayDTO>builder()
                .onEdit(canEditCategory, this::handleEditBtn)
                .onDelete(canDeleteCategory, row -> row.getId() != 1, this::handleDeleteBtn);
        tlb_col_actions.setCellFactory(actions.build());
        tlb_col_actions.setVisible(actions.hasActions());
    }

    private void loadComboBox() {
        cbSearchBy.getItems().addAll(AppMessages.text("ui.category.all.code.name"), AppMessages.text("ui.category.code.category"), AppMessages.text("ui.category.name.category"));

        StatusService statusService = StatusService.getInstance();
        StatusDTO allStatus = new StatusDTO(-1, AppMessages.text("ui.category.all.status"));
        cbStatusFilter.getItems().add(allStatus);
        cbStatusFilter.getItems().addAll(statusService.getAllByType(StatusType.CATEGORY));

        if (cbUsageFilter != null) {
            cbUsageFilter.getItems().setAll(AppMessages.text("ui.category.all"), AppMessages.text("ui.category.with.product"), AppMessages.text("ui.category.no.product"));
            cbUsageFilter.getSelectionModel().selectFirst();
        }

        cbSearchBy.getSelectionModel().selectFirst();
        cbStatusFilter.getSelectionModel().selectFirst();
    }

    @Override
    public void setupListeners() {
        btnCategoryTemplate.setOnAction(event -> categoryExcel(true, false));
        btnCategoryImport.setOnAction(event -> categoryExcel(false, true));
        btnCategoryExport.setOnAction(event -> categoryExcel(false, false));
        cbSearchBy.setOnAction(event -> applyFilters());
        if (cbUsageFilter != null) {
            cbUsageFilter.setOnAction(event -> applyFilters());
        }
        if (dpCreatedFrom != null) {
            dpCreatedFrom.setOnAction(event -> applyFilters());
        }
        if (dpCreatedTo != null) {
            dpCreatedTo.setOnAction(event -> applyFilters());
        }

        refreshBtn.setOnAction(event -> {
            resetFilters();
            Stage currentStage = (Stage) refreshBtn.getScene().getWindow();
            NotificationUtils.showToast(currentStage, AppMessages.GENERAL_REFRESH_SUCCESS);
        });

        addBtn.setOnAction(event -> handleAddBtn());
    }

    // =====================
    // 3️⃣ CRUD HANDLERS
    // =====================
    private void handleAddBtn() {
        CategoryModalController modalController = new ModalBuilder<CategoryModalController>(
                "/GUI/CategoryModal.fxml", CategoryModalController.class)
                .setTitle(AppMessages.text("ui.category.add.category"))
                .modeAdd()
                .open();

        if (modalController != null && modalController.isSaved()) {
            Stage currentStage = (Stage) addBtn.getScene().getWindow();
            NotificationUtils.showToast(currentStage, modalController.getResultMessage());
            pagedTable.refresh();
        }
    }

    private void handleEditBtn(CategoryDisplayDTO category) {
        if (category == null) {
            NotificationUtils.showErrorAlert(AppMessages.CATEGORY_NO_SELECTION, AppMessages.DIALOG_TITLE);
            return;
        }
        selectedCategory = category;

        CategoryModalController modalController = new ModalBuilder<CategoryModalController>(
                "/GUI/CategoryModal.fxml", CategoryModalController.class)
                .setTitle(AppMessages.text("ui.category.edit.category"))
                .modeEdit()
                .configure(c -> c.setCategory(category.getId()))
                .open();

        if (modalController != null && modalController.isSaved()) {
            Stage currentStage = (Stage) tblCategory.getScene().getWindow();
            NotificationUtils.showToast(currentStage, modalController.getResultMessage());
            pagedTable.refresh();
        }
    }

    private void categoryExcel(boolean template, boolean importing) {
        var chooser = new javafx.stage.FileChooser();
        chooser.setTitle(importing ? AppMessages.text("ui.category.import.category") : template ? AppMessages.text("ui.category.save.template.category") : AppMessages.text("ui.category.export.category"));
        chooser.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter("Excel (*.xlsx)", "*.xlsx"));
        if (!importing) chooser.setInitialFileName(template ? "MauNhapTheLoai.xlsx" : "TheLoai.xlsx");
        var owner = (Stage) btnCategoryExport.getScene().getWindow();
        var file = importing ? chooser.showOpenDialog(owner) : chooser.showSaveDialog(owner);
        if (file == null) return;

        var button = importing ? btnCategoryImport : template ? btnCategoryTemplate : btnCategoryExport;
        button.setDisable(true);
        TaskUtil.executeSecure(loadingOverlay,
                importing || template ? PermissionKey.CATEGORY_INSERT : PermissionKey.CATEGORY_LIST_VIEW, () -> {
                    if (importing) return com.legoshop.service.CategoryWorkbook.importFile(file);
                    try {
                        if (template) {
                            com.legoshop.service.CategoryWorkbook.writeTemplate(file);
                        } else {
                            com.legoshop.service.CategoryWorkbook.export(file);
                        }
                        return new com.legoshop.dto.BUSResult(com.legoshop.enums.BUSOperationResult.SUCCESS,
                                AppMessages.text("category.excel.saved"));
                    } catch (java.io.IOException error) {
                        return new com.legoshop.dto.BUSResult(com.legoshop.enums.BUSOperationResult.FAIL,
                                AppMessages.text("category.excel.failed"));
                    }
                }, result -> {
                    NotificationUtils.showToast(owner, result.getMessage());
                    if (importing) applyFilters();
                }, TaskUtil::showFailure, () -> button.setDisable(false));
    }

    private void handleDeleteBtn(CategoryDisplayDTO category) {
        ConfirmedAction.run(tblCategory, loadingOverlay, category,
                AppMessages.CATEGORY_NO_SELECTION, AppMessages.CATEGORY_DELETE_CONFIRM, PermissionKey.CATEGORY_DELETE,
                row -> categoryService.delete(row.getId()), () -> pagedTable.firstPage(false));
    }

    // =====================
    // 4️⃣ FILTER & PERMISSION
    // =====================
    @Override
    public void applyFilters() {
        pagedTable.firstPage(true);
    }

    @Override
    public void resetFilters() {
        pagedTable.resetFilters(() -> {
            cbSearchBy.getSelectionModel().selectFirst();
            if (cbUsageFilter != null) {
                cbUsageFilter.getSelectionModel().selectFirst();
            }
            if (dpCreatedFrom != null) {
                dpCreatedFrom.setValue(null);
            }
            if (dpCreatedTo != null) {
                dpCreatedTo.setValue(null);
            }
        });
    }

    private int resolveSearchBy() {
        if (cbSearchBy == null || cbSearchBy.getValue() == null) {
            return 0;
        }
        return switch (cbSearchBy.getValue()) {
            case String label when AppMessages.text("ui.category.code.category").equals(label) -> 1;
            case String label when AppMessages.text("ui.category.name.category").equals(label) -> 2;
            default -> 0;
        };
    }

    private int resolveUsageFilter() {
        if (cbUsageFilter == null || cbUsageFilter.getValue() == null) {
            return 0;
        }
        return switch (cbUsageFilter.getValue()) {
            case String label when AppMessages.text("ui.category.with.product").equals(label) -> 1;
            case String label when AppMessages.text("ui.category.no.product").equals(label) -> 2;
            default -> 0;
        };
    }

    @Override
    public void hideButtonWithoutPermission() {
        btnCategoryImport.setDisable(!session.hasPermission(PermissionKey.CATEGORY_INSERT));
        btnCategoryTemplate.setDisable(!session.hasPermission(PermissionKey.CATEGORY_INSERT));
        boolean canView = session.hasPermission(PermissionKey.CATEGORY_LIST_VIEW);

        if (!canView) {
            mainContent.setVisible(false);
            mainContent.setManaged(false);
            NotificationUtils.showErrorAlert(AppMessages.UNAUTHORIZED, AppMessages.DIALOG_TITLE);
            return;
        }

        boolean canAdd = session.hasPermission(PermissionKey.CATEGORY_INSERT);
        canEditCategory = session.hasPermission(PermissionKey.CATEGORY_UPDATE);
        canDeleteCategory = session.hasPermission(PermissionKey.CATEGORY_DELETE);

        if (!canAdd)
            UiUtils.gI().setVisibleItem(addBtn);
    }

    private boolean isNotSelectedCategory() {
        selectedCategory = tblCategory.getSelectionModel().getSelectedItem();
        return selectedCategory == null;
    }
}
