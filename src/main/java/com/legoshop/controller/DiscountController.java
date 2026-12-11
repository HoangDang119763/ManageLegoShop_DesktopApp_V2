
package com.legoshop.controller;

import com.legoshop.ui.component.ConfirmedAction;
import com.legoshop.ui.component.PaginationController;
import com.legoshop.ui.component.RowActionCell;
import com.legoshop.ui.component.SearchField;

import com.legoshop.service.DetailDiscountService;
import com.legoshop.service.DiscountService;
import com.legoshop.service.DiscountWorkbook;
import com.legoshop.dto.DetailDiscountDTO;
import com.legoshop.dto.DiscountDTO;
import com.legoshop.dto.PagedResponse;
import com.legoshop.enums.DiscountType;
import com.legoshop.enums.PermissionKey;
import com.legoshop.controller.ScreenController;
import com.legoshop.security.SessionManagerService;
import com.legoshop.util.AppMessages;
import com.legoshop.ui.dialog.FileDialogUtils;
import com.legoshop.ui.dialog.ModalBuilder;
import com.legoshop.ui.notification.NotificationUtils;
import com.legoshop.ui.task.TaskUtil;
import com.legoshop.ui.UiUtils;
import com.legoshop.validation.ValidationUtils;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;

public class DiscountController implements ScreenController {
    @FXML
    private TableView<DiscountDTO> tblDiscount;
    @FXML
    private TableColumn<DiscountDTO, Integer> tlb_col_code;
    @FXML
    private TableColumn<DiscountDTO, String> tlb_col_name;
    @FXML
    private TableColumn<DiscountDTO, String> tlb_col_type;
    @FXML
    private TableColumn<DiscountDTO, String> tlb_col_startDate;
    @FXML
    private TableColumn<DiscountDTO, String> tlb_col_endDate;
    @FXML
    private TableColumn<DiscountDTO, Void> tlb_col_actions;
    @FXML
    private TableView<DetailDiscountDTO> tblDetailDiscount;
    @FXML
    private TableColumn<DetailDiscountDTO, String> tlb_col_totalPriceInvoice;
    @FXML
    private TableColumn<DetailDiscountDTO, String> tlb_col_discountAmount;
    @FXML
    private TextField code, name, type, startDate, endDate;
    @FXML
    private SearchField searchField;
    @FXML
    private Button addBtn, refreshBtn, advanceSearchBtn, btnDownloadTemplate, btnImportExcel, btnExportExcel;
    private TextField txtSearch;
    private boolean canEditDiscount;
    private boolean canDeleteDiscount;
    @FXML
    private PaginationController paginationController;
    @FXML
    private ComboBox<String> cbTypeFilter;
    @FXML
    private ComboBox<String> cbStatusFilter;
    @FXML
    private DatePicker dpFromDate;
    @FXML
    private DatePicker dpToDate;
    @FXML
    private StackPane loadingOverlay;
    @FXML
    private AnchorPane mainContent;

    private String keyword = "";
    private DiscountDTO selectedDiscount;
    private SessionManagerService session;
    private DiscountService discountService;
    private static final int PAGE_SIZE = 10;
    private boolean isResetting = false;

    @FXML
    public void initialize() {
        txtSearch = searchField.getTextField();
        tblDiscount.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        tblDetailDiscount.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        Platform.runLater(() -> tblDiscount.getSelectionModel().clearSelection());
        Platform.runLater(() -> tblDetailDiscount.getSelectionModel().clearSelection());
        session = SessionManagerService.getInstance();
        discountService = DiscountService.getInstance();
        hideButtonWithoutPermission();
        loadComboBox();
        setupListeners();

        loadTable();
        setupPagination();
        applyFilters();
    }

    @Override
    public void loadTable() {
        ValidationUtils validationUtils = ValidationUtils.getInstance();
        tlb_col_code.setCellValueFactory(new PropertyValueFactory<>("code"));
        tlb_col_name.setCellValueFactory(new PropertyValueFactory<>("name"));
        tlb_col_type.setCellValueFactory(
                cellData -> formatCell(DiscountType.fromCode(cellData.getValue().getType()).getDisplayName()));
        tlb_col_startDate.setCellValueFactory(
                cellData -> formatCell(validationUtils.formatDateTime(cellData.getValue().getStartDate())));
        tlb_col_endDate.setCellValueFactory(
                cellData -> formatCell(validationUtils.formatDateTime(cellData.getValue().getEndDate())));
        UiUtils.gI().addTooltipToColumn(tlb_col_name, 22);
        tblDiscount.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);

        RowActionCell.Builder<DiscountDTO> actions = RowActionCell.<DiscountDTO>builder()
                .onEdit(canEditDiscount,
                        row -> row.getEndDate() == null || !row.getEndDate().isBefore(LocalDate.now()),
                        this::handleEditBtn)
                .onDelete(canDeleteDiscount, this::handleDeleteBtn);
        tlb_col_actions.setCellFactory(actions.build());
        tlb_col_actions.setVisible(actions.hasActions());
    }

    public void loadSubTable(String discountCode) {
        if (discountCode == null || discountCode.isEmpty())
            return;
        ValidationUtils validationUtils = ValidationUtils.getInstance();
        this.code.setText(selectedDiscount.getCode());
        this.name.setText(selectedDiscount.getName());
        this.type.setText(DiscountType.fromCode(selectedDiscount.getType()).getDisplayName());
        this.startDate.setText(validationUtils.formatDateTime(selectedDiscount.getStartDate()));
        this.endDate.setText(validationUtils.formatDateTime(selectedDiscount.getEndDate()));

        // Setup detail table columns
        tlb_col_totalPriceInvoice.setCellValueFactory(
                cellData -> formatCell(validationUtils.formatCurrency(cellData.getValue().getTotalPriceInvoice())));
        tlb_col_discountAmount.setCellValueFactory(cellData -> {
            BigDecimal discountValue = cellData.getValue().getDiscountAmount();
            if (!isNotSelectedDiscount() && selectedDiscount.getType() == DiscountType.PERCENTAGE.getCode()) {
                // Type PERCENTAGE: Giảm theo phần trăm (%)
                return formatCell(validationUtils.formatCurrency(discountValue) + " %");
            } else {
                // Type FIXED_AMOUNT: Giảm trực tiếp bằng số tiền
                return formatCell(validationUtils.formatCurrency(discountValue));
            }
        });
        UiUtils.gI().addTooltipToColumn(tlb_col_discountAmount, 10);
        TaskUtil.executeSecure(null, PermissionKey.DISCOUNT_LIST_VIEW,
                () -> DetailDiscountService.getInstance().getAllDetailDiscountByDiscountId(discountCode),
                result -> {
                    ArrayList<DetailDiscountDTO> detailDiscounts = result.getData();
                    if (!detailDiscounts.isEmpty()) {
                        tblDetailDiscount.setItems(FXCollections.observableArrayList(detailDiscounts));
                        Stage currentStage = (Stage) tblDetailDiscount.getScene().getWindow();
                        NotificationUtils.showToast(currentStage, result.getMessage());
                    }
                });
    }

    private SimpleStringProperty formatCell(String value) {
        return new SimpleStringProperty(value);
    }

    @Override
    public void setupListeners() {
        tblDiscount.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) -> {
            selectedDiscount = newSel;
            if (newSel != null) {
                loadSubTable(newSel.getCode());
            } else {
                tblDetailDiscount.getItems().clear();
            }
        });
        UiUtils.gI().applySearchDebounce(txtSearch, 500, () -> handleKeywordChange());
        refreshBtn.setOnAction(event -> {
            resetFilters();
            Stage currentStage = (Stage) refreshBtn.getScene().getWindow();
            NotificationUtils.showToast(currentStage, AppMessages.GENERAL_REFRESH_SUCCESS);
        });
        advanceSearchBtn.setOnAction(e -> handleAdvanceSearch());
        if (cbTypeFilter != null) cbTypeFilter.setOnAction(e -> { if (!isResetting) applyFilters(); });
        if (cbStatusFilter != null) cbStatusFilter.setOnAction(e -> { if (!isResetting) applyFilters(); });
        if (dpFromDate != null) dpFromDate.setOnAction(e -> { if (!isResetting) applyFilters(); });
        if (dpToDate != null) dpToDate.setOnAction(e -> { if (!isResetting) applyFilters(); });
        addBtn.setOnAction(event -> handleAddBtn());
        btnDownloadTemplate.setOnAction(e -> handleDownloadTemplate());
        btnImportExcel.setOnAction(e -> handleImportExcel());
        btnExportExcel.setOnAction(e -> handleExportExcel());
    }

    private void clearSubTable() {
        this.code.setText("");
        this.name.setText("");
        this.type.setText("");
        this.startDate.setText("");
        this.endDate.setText("");
        tblDetailDiscount.setItems(FXCollections.observableArrayList());
        tblDetailDiscount.getSelectionModel().clearSelection();
    }

    private void setupPagination() {
        paginationController.init(0, PAGE_SIZE, pageIndex -> {
            loadPageData(pageIndex, true);
        });
    }

    private void loadComboBox() {
        if (cbTypeFilter != null) {
            cbTypeFilter.getItems().setAll("Tất cả loại", "Phần trăm", "Giảm cứng");
            cbTypeFilter.getSelectionModel().selectFirst();
        }
        if (cbStatusFilter != null) {
            cbStatusFilter.getItems().setAll("Tất cả", "Đang áp dụng", "Sắp diễn ra", "Đã hết hạn");
            cbStatusFilter.getSelectionModel().selectFirst();
        }
    }

    private int resolveTypeFilter() {
        if (cbTypeFilter == null || cbTypeFilter.getValue() == null) return -1;
        return switch (cbTypeFilter.getValue()) {
            case "Phần trăm" -> 0;
            case "Giảm cứng" -> 1;
            default -> -1;
        };
    }

    private int resolveStatusFilter() {
        if (cbStatusFilter == null || cbStatusFilter.getValue() == null) return 0;
        return switch (cbStatusFilter.getValue()) {
            case "Đang áp dụng" -> 1;
            case "Sắp diễn ra" -> 2;
            case "Đã hết hạn" -> 3;
            default -> 0;
        };
    }

    private void loadPageData(int pageIndex, boolean showOverlay) {
        String keyword = txtSearch.getText().trim();
        StackPane overlay = showOverlay ? loadingOverlay : null;
        TaskUtil.executeSecure(overlay, PermissionKey.DISCOUNT_LIST_VIEW,
                () -> DiscountService.getInstance().filterDiscountsPagedForManage(keyword, resolveTypeFilter(), resolveStatusFilter(), dpFromDate != null ? dpFromDate.getValue() : null, dpToDate != null ? dpToDate.getValue() : null, pageIndex, paginationController.getPageSize()),
                result -> {
                    // Lấy dữ liệu DiscountDTO
                    PagedResponse<DiscountDTO> res = result.getPagedData();

                    if (res != null) {
                        tblDiscount.setItems(FXCollections.observableArrayList(res.getItems()));
                        int totalItems = res.getTotalItems();
                        int pageCount = (int) Math.ceil((double) totalItems / paginationController.getPageSize());
                        paginationController.setPageCount(pageCount > 0 ? pageCount : 1);
                    }
                    tblDiscount.getSelectionModel().clearSelection();
                });
    }

    private void handleKeywordChange() {
        if (isResetting)
            return;

        String newKeyword = txtSearch.getText().trim();
        if (newKeyword.equals(keyword))
            return;

        keyword = newKeyword;
        applyFilters();
    }

    @Override
    public void applyFilters() {
        clearSubTable();
        if (paginationController.getCurrentPage() == 0) {
            loadPageData(0, true); // Trường hợp đang ở trang 0 rồi thì phải gọi thủ công
        } else {
            paginationController.setCurrentPage(0);
        }
    }

    @Override
    public void resetFilters() {
        isResetting = true;

        txtSearch.clear();
        if (cbTypeFilter != null) cbTypeFilter.getSelectionModel().selectFirst();
        if (cbStatusFilter != null) cbStatusFilter.getSelectionModel().selectFirst();
        if (dpFromDate != null) dpFromDate.setValue(null);
        if (dpToDate != null) dpToDate.setValue(null);
        keyword = "";
        clearSubTable();

        applyFilters();

        javafx.application.Platform.runLater(() -> isResetting = false);
    }

    private void handleAdvanceSearch() {
        // DiscountAdvanceSearchModalController modalController =
        // UiUtils.gI().openStageWithController(
        // "/GUI/DiscountAdvanceSearchModal.fxml",
        // null,
        // "Tiềm kiếm nâng cao");
        // if (modalController != null && modalController.isSaved()) {
        // tblDiscount.setItems(FXCollections.observableArrayList(modalController.getFilteredDiscounts()));
        // tblDiscount.getSelectionModel().clearSelection();
        // clearSubTable();
        // }
    }

    private void handleAddBtn() {
        DiscountModalController modalController = new ModalBuilder<DiscountModalController>(
                "/GUI/DiscountModal.fxml", DiscountModalController.class)
                .setTitle(AppMessages.text("ui.discount.add.promotion"))
                .modeAdd()
                .open();
        if (modalController != null && modalController.isSaved()) {
            Stage currentStage = (Stage) addBtn.getScene().getWindow();
            NotificationUtils.showToast(currentStage, modalController.getResultMessage());
            loadPageData(paginationController.getCurrentPage(), false);
            clearSubTable();
        }
    }

    private void handleEditBtn(DiscountDTO discount) {
        if (discount == null) {
            NotificationUtils.showErrorAlert(AppMessages.DISCOUNT_NO_SELECTION, AppMessages.DIALOG_TITLE);
            return;
        }
        selectedDiscount = discount;

        if (discount.getEndDate().isBefore(LocalDate.now())) {
            NotificationUtils.showErrorAlert(AppMessages.text("discount.lock.outdate"),
                    AppMessages.text("dialog.title"));
            return;
        }
        DiscountModalController modalController = new ModalBuilder<DiscountModalController>(
                "/GUI/DiscountModal.fxml", DiscountModalController.class)
                .setTitle(AppMessages.text("ui.discount.edit.promotion"))
                .modeEdit()
                .configure(c -> c.setDiscount(discount.getCode()))
                .open();
        if (modalController != null && modalController.isSaved()) {
            Stage currentStage = (Stage) tblDiscount.getScene().getWindow();
            NotificationUtils.showToast(currentStage, modalController.getResultMessage());
            loadPageData(paginationController.getCurrentPage(), false);
            clearSubTable();
        }
    }

    private void handleDeleteBtn(DiscountDTO discount) {
        ConfirmedAction.run(tblDiscount, loadingOverlay, discount,
                AppMessages.DISCOUNT_NO_SELECTION, AppMessages.DISCOUNT_DELETE_CONFIRM, PermissionKey.DISCOUNT_DELETE,
                row -> discountService.deleteFullDiscount(row.getCode()), () -> {
                    loadPageData(paginationController.getCurrentPage(), false);
                    clearSubTable();
                });
    }

    private void handleDownloadTemplate() {
        Stage stage = (Stage) btnDownloadTemplate.getScene().getWindow();
        java.io.File target = FileDialogUtils.chooseSaveExcel(stage, AppMessages.text("ui.discount.save.template.import.promotion"), "MauNhapKhuyenMai.xlsx");
        if (target == null) return;
        TaskUtil.executeSecure(loadingOverlay, PermissionKey.DISCOUNT_INSERT,
                () -> DiscountWorkbook.writeTemplate(target),
                result -> {
                    if (result.isSuccess()) NotificationUtils.showToast(stage, result.getMessage());
                    else NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.DIALOG_TITLE);
                });
    }

    private void handleImportExcel() {
        Stage stage = (Stage) btnImportExcel.getScene().getWindow();
        java.io.File file = FileDialogUtils.chooseOpenExcel(stage, AppMessages.text("ui.discount.select.excel.import.promotion"));
        if (file == null) return;
        TaskUtil.executeSecure(loadingOverlay, PermissionKey.DISCOUNT_INSERT,
                () -> DiscountWorkbook.importFile(file),
                result -> {
                    if (result.isSuccess()) {
                        NotificationUtils.showToast(stage, result.getMessage());
                        loadPageData(0, false);
                        clearSubTable();
                    } else {
                        NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.DIALOG_TITLE);
                    }
                });
    }

    private void handleExportExcel() {
        Stage stage = (Stage) btnExportExcel.getScene().getWindow();
        java.io.File target = FileDialogUtils.chooseSaveExcel(stage, AppMessages.text("ui.discount.save.list.promotion"), "DanhSachKhuyenMai.xlsx");
        if (target == null) return;
        TaskUtil.executeSecure(loadingOverlay, PermissionKey.DISCOUNT_LIST_VIEW,
                () -> DiscountWorkbook.export(target),
                result -> {
                    if (result.isSuccess()) NotificationUtils.showToast(stage, result.getMessage());
                    else NotificationUtils.showErrorAlert(result.getMessage(), AppMessages.DIALOG_TITLE);
                });
    }

    @Override
    public void hideButtonWithoutPermission() {
        boolean canView = session.hasPermission(PermissionKey.DISCOUNT_LIST_VIEW);

        if (!canView) {
            mainContent.setVisible(false);
            mainContent.setManaged(false);
            NotificationUtils.showErrorAlert(AppMessages.UNAUTHORIZED, AppMessages.DIALOG_TITLE);
            return;
        }

        boolean canAdd = SessionManagerService.getInstance().hasPermission(PermissionKey.DISCOUNT_INSERT);
        canEditDiscount = SessionManagerService.getInstance().hasPermission(PermissionKey.DISCOUNT_UPDATE);
        canDeleteDiscount = SessionManagerService.getInstance().hasPermission(PermissionKey.DISCOUNT_DELETE);

        if (!canAdd) {
            UiUtils.gI().setReadOnlyItem(addBtn);
            UiUtils.gI().setVisibleItem(btnDownloadTemplate);
            UiUtils.gI().setVisibleItem(btnImportExcel);
        }
    }

    private boolean isNotSelectedDiscount() {
        selectedDiscount = tblDiscount.getSelectionModel().getSelectedItem();
        return selectedDiscount == null;
    }

}
