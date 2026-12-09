package com.legoshop.controller;

import com.legoshop.util.AppMessages;

import com.legoshop.service.DiscountService;
import com.legoshop.dto.DiscountDTO;
import com.legoshop.enums.DiscountType;
import com.legoshop.ui.notification.NotificationUtils;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import lombok.Getter;

import java.time.LocalDate;
import java.util.ArrayList;

public class DiscountAdvanceSearchModalController {
    @FXML
    private Button saveBtn, closeBtn;
    @FXML
    private TextField txtDiscountName;
    @FXML
    private DatePicker dpStartDate;
    @FXML
    private DatePicker dpEndDate;
    @FXML
    private ComboBox<String> cbTypeDiscount;
    private String discountName;
    private LocalDate startDate;
    private LocalDate endDate;
    private int type = 0;
    @Getter
    private boolean isSaved;
    @Getter
    private ArrayList<DiscountDTO> filteredDiscounts;

    @FXML
    public void initialize() {
        loadComboBox();
        setupListeners();
    }

    private void loadComboBox() {
        cbTypeDiscount.getItems().addAll(DiscountType.PERCENTAGE.getDisplayName(),
                DiscountType.FIXED_AMOUNT.getDisplayName());
        cbTypeDiscount.getSelectionModel().selectFirst();
    }

    public void setupListeners() {
        saveBtn.setOnAction(e -> handleSave());
        closeBtn.setOnAction(e -> handleClose());
    }

    private void handleSave() {
        this.discountName = txtDiscountName.getText();
        this.type = DiscountType.fromDisplayName(cbTypeDiscount.getValue()).getCode();
        this.startDate = dpStartDate.getValue();
        this.endDate = dpEndDate.getValue();
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            NotificationUtils.showErrorAlert(AppMessages.text("discount-advance-search-modal-controller.ngay-bat-dau-khong-duoc-lon-hon-ngay"), AppMessages.text("dialog.title"));
            return;
        }

        filteredDiscounts = DiscountService.getInstance().filterDiscountsAdvance(discountName, type, startDate, endDate);
        int numResult = filteredDiscounts.size();
        if (numResult != 0) {
            NotificationUtils.showErrorAlert(AppMessages.text("discount-advance-search-modal-controller.tim-thay") + numResult + AppMessages.text("discount-advance-search-modal-controller.ket-qua-phu-hop"), AppMessages.text("dialog.title"));
            this.isSaved = true;
            handleClose();
        } else {
            NotificationUtils.showErrorAlert(AppMessages.text("discount-advance-search-modal-controller.khong-tim-thay-ket-qua-phu-hop"), AppMessages.text("dialog.title"));
        }
    }

    private void handleClose() {
        if (closeBtn.getScene() != null && closeBtn.getScene().getWindow() != null) {
            Stage stage = (Stage) closeBtn.getScene().getWindow();
            stage.close();
        }
    }
}
