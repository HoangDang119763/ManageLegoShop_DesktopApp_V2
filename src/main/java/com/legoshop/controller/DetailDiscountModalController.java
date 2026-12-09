package com.legoshop.controller;

import com.legoshop.util.AppMessages;

import com.legoshop.dto.DetailDiscountDTO;
import com.legoshop.enums.DiscountType;
import com.legoshop.controller.ModalController;
import com.legoshop.ui.notification.NotificationUtils;
import com.legoshop.validation.ValidationUtils;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.ArrayList;

public class DetailDiscountModalController implements ModalController {
    @FXML
    private Label modalName;
    @FXML
    private TextField txtTypeDiscount;
    @FXML
    private TextField txtTotalPriceInvoice;
    @FXML
    private TextField txtDiscountAmount;
    @FXML
    private Button saveBtn, closeBtn;
    @Getter
    private boolean isSaved;
    private int typeModal;
    private int typeDiscount;

    /**
     * Interface implementation - match ModalController signature
     */
    @Override
    public void setTypeModal(int mode) {
        setTypeModal(mode, 0); // Default typeDiscount = 0 (hard discount)
    }

    /**
     * Overload method with additional parameter
     */
    @Getter
    private DetailDiscountDTO detailDiscount;
    private ArrayList<DetailDiscountDTO> arrDetailDiscount = new ArrayList<>();

    @FXML
    public void initialize() {
        setupListeners();
        arrDetailDiscount.clear();
    }

    public void setupListeners() {
        saveBtn.setOnAction(e -> handleSave());
        closeBtn.setOnAction(e -> handleClose());
    }

    private void handleSave() {
        if (typeModal == 0) {
            insertDetailDiscount();

        } else {
            updateDetailDiscount();
        }
    }

    private boolean isValidInput() {
        boolean isValid = true;
        String totalPriceInvoice = txtTotalPriceInvoice.getText().trim();
        String discountAmount = txtDiscountAmount.getText().trim();

        ValidationUtils validator = ValidationUtils.getInstance();

        if (totalPriceInvoice.isEmpty()) {
            NotificationUtils.showErrorAlert(AppMessages.text("detail-discount-modal-controller.tong-tien-hoa-don-toi-thieu-khong-duoc"), AppMessages.text("dialog.title"));
            clearAndFocus(txtTotalPriceInvoice);
            isValid = false;
        } else if (isValid) {
            try {
                BigDecimal totalPrice = new BigDecimal(totalPriceInvoice);
                if (!validator.formatCurrency(totalPrice, 12, 2, false)) {
                    NotificationUtils.showErrorAlert(
                            AppMessages.text("detail-discount-modal-controller.tong-tien-hoa-don-toi-thieu-khong-hop"),
                            AppMessages.text("dialog.title"));
                    clearAndFocus(txtTotalPriceInvoice);
                    isValid = false;
                }
            } catch (NumberFormatException e) {
                NotificationUtils.showErrorAlert(AppMessages.text("detail-discount-modal-controller.tong-tien-hoa-don-toi-thieu-phai-la"), AppMessages.text("dialog.title"));
                clearAndFocus(txtTotalPriceInvoice);
                isValid = false;
            }
        }

        if (isValid && discountAmount.isEmpty()) {
            NotificationUtils.showErrorAlert(AppMessages.text("detail-discount-modal-controller.so-tien-giam-gia-khong-duoc-de-trong"), AppMessages.text("dialog.title"));
            clearAndFocus(txtDiscountAmount);
            isValid = false;
        } else if (isValid) {
            try {
                BigDecimal discount = new BigDecimal(discountAmount);
                if (typeDiscount == DiscountType.PERCENTAGE.getCode()) {
                    // Giảm theo phần trăm: từ >0 đến <100
                    if (discount.compareTo(BigDecimal.ZERO) <= 0 || discount.compareTo(BigDecimal.valueOf(100)) >= 0) {
                        NotificationUtils.showErrorAlert(AppMessages.text("detail-discount-modal-controller.phan-tram-giam-gia-phai-lon-hon-0"),
                                AppMessages.text("dialog.title"));
                        clearAndFocus(txtDiscountAmount);
                        isValid = false;
                    }
                } else if (typeDiscount == DiscountType.FIXED_AMOUNT.getCode()) {
                    // Giảm cứng: số tiền, không âm, > 0
                    if (!validator.formatCurrency(discount, 10, 2, false)) {
                        NotificationUtils.showErrorAlert(
                                AppMessages.text("detail-discount-modal-controller.so-tien-giam-gia-khong-hop-le-toi"),
                                AppMessages.text("dialog.title"));
                        clearAndFocus(txtDiscountAmount);
                        isValid = false;
                    }
                } else {
                    NotificationUtils.showErrorAlert(AppMessages.text("detail-discount-modal-controller.loai-khuyen-mai-khong-hop-le"), AppMessages.text("dialog.title"));
                    isValid = false;
                }
            } catch (NumberFormatException e) {
                NotificationUtils.showErrorAlert(AppMessages.text("detail-discount-modal-controller.so-tien-giam-gia-phai-la-so"), AppMessages.text("dialog.title"));
                clearAndFocus(txtDiscountAmount);
                isValid = false;
            }
        }

        return isValid;
    }

    private void insertDetailDiscount() {
        if (isValidInput()) {
            DetailDiscountDTO tempDetailDiscount = new DetailDiscountDTO("",
                    new BigDecimal(txtTotalPriceInvoice.getText().trim()),
                    new BigDecimal(txtDiscountAmount.getText().trim()));
            isSaved = true;
            detailDiscount = tempDetailDiscount;
            handleClose();
        }
    }

    private void updateDetailDiscount() {
        if (isValidInput()) {
            BigDecimal totalPriceInvoice = new BigDecimal(txtTotalPriceInvoice.getText().trim());
            BigDecimal discountAmount = new BigDecimal(txtDiscountAmount.getText().trim());
            isSaved = true;
            detailDiscount.setTotalPriceInvoice(totalPriceInvoice);
            detailDiscount.setDiscountAmount(discountAmount);
            handleClose();
        }
    }

    public void setTypeModal(int type, int typeDiscount) {
        if (type != 0 && type != 1)
            handleClose();
        typeModal = type;
        this.typeDiscount = typeDiscount;
        txtTypeDiscount.setText(
                typeDiscount == DiscountType.PERCENTAGE.getCode() ? DiscountType.PERCENTAGE.getDisplayName()
                        : DiscountType.FIXED_AMOUNT.getDisplayName());
        if (typeModal == 0) {
            modalName.setText("Thêm chi tiết khuyến mãi");
        } else {
            if (detailDiscount == null)
                handleClose();
            modalName.setText("Sửa chi tiết khuyến mãi");
        }
    }

    public void setDetailDiscount(DetailDiscountDTO detailDiscount) {
        this.detailDiscount = detailDiscount;
        txtTotalPriceInvoice.setText(detailDiscount.getTotalPriceInvoice().toString());
        txtDiscountAmount.setText(detailDiscount.getDiscountAmount().toString());
    }

    private void handleClose() {
        if (closeBtn.getScene() != null && closeBtn.getScene().getWindow() != null) {
            Stage stage = (Stage) closeBtn.getScene().getWindow();
            stage.close();
        }
    }

    private void clearAndFocus(TextField textField) {
        textField.requestFocus();
    }
}
