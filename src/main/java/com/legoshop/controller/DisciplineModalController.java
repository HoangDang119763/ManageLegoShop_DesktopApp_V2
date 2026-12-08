package com.legoshop.controller;

import com.legoshop.service.FineService;
import com.legoshop.dto.FineDTO;
import com.legoshop.enums.Status.FineType;
import com.legoshop.ui.notification.NotificationUtils;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.LocalDate;

public class DisciplineModalController {
    private static final Logger log = LoggerFactory.getLogger(DisciplineModalController.class);

    @FXML
    private ComboBox<String> cbDisciplineType;

    @FXML
    private TextArea taReason;

    @FXML
    private DatePicker dpDisciplineDate;

    @FXML
    private TextField txtFineAmount;

    @FXML
    private Button btnSave;

    @FXML
    private Button btnCancel;

    private FineService fineService;
    private int employeeId;
    private DisciplineRewardTabController parentController;

    @FXML
    public void initialize() {
        log.info("Initializing DisciplineModalController");
        fineService = FineService.getInstance();

        setupButtons();
        dpDisciplineDate.setValue(LocalDate.now());
    }

    private void setupButtons() {
        btnSave.setOnAction(event -> saveDiscipline());
        btnCancel.setOnAction(event -> closeModal());
    }

    private void saveDiscipline() {
        // Validation
        if (cbDisciplineType.getValue() == null || cbDisciplineType.getValue().isEmpty()) {
            NotificationUtils.showErrorAlert("Lỗi", "Vui lòng chọn loại kỷ luật");
            return;
        }

        if (taReason.getText() == null || taReason.getText().isEmpty()) {
            NotificationUtils.showErrorAlert("Lỗi", "Vui lòng nhập lý do kỷ luật");
            return;
        }

        if (dpDisciplineDate.getValue() == null) {
            NotificationUtils.showErrorAlert("Lỗi", "Vui lòng chọn ngày kỷ luật");
            return;
        }

        // Parse amount
        BigDecimal fineAmount = BigDecimal.ZERO;
        try {
            String amountStr = txtFineAmount.getText().replace(",", "").trim();
            if (!amountStr.isEmpty()) {
                fineAmount = new BigDecimal(amountStr);
                
                // ✅ FIX: Chỉ cho nhập số dương
                if (fineAmount.signum() <= 0) {
                    NotificationUtils.showErrorAlert("Lỗi", "Số tiền phạt phải là số dương (> 0)");
                    return;
                }
            } else {
                NotificationUtils.showErrorAlert("Lỗi", "Vui lòng nhập số tiền phạt");
                return;
            }
        } catch (Exception e) {
            NotificationUtils.showErrorAlert("Lỗi", "Số tiền không hợp lệ");
            return;
        }

        // Create DTO
        FineDTO fine = new FineDTO();
        fine.setEmployeeId(employeeId);
        fine.setFineLevel(cbDisciplineType.getValue());
        fine.setReason(taReason.getText());
        fine.setAmount(fineAmount);
        fine.setFinePay(BigDecimal.ZERO); 
        fine.setCreatedAt(java.time.LocalDateTime.now());
        
        // SỬ DỤNG ENUM TẠI ĐÂY:
        // Thay vì dùng fine.setType("DISCIPLINE"), ta dùng Enum để đảm bảo chính xác
        fine.setType(FineType.DISCIPLINE.name()); 

        new Thread(() -> {
            // Giả định Admin thực hiện (Role=1, ID=1)
            if (fineService.insert(fine, 1, 1)) {
                Platform.runLater(() -> {
                    NotificationUtils.showInfoAlert("Thành công", "Thêm bản kỷ luật thành công");
                    if (parentController != null) parentController.loadEmployeeDisciplines(employeeId);
                    closeModal();
                });
            } else {
                Platform.runLater(() -> NotificationUtils.showErrorAlert("Thất bại", "Lỗi hệ thống hoặc bạn không có quyền thực hiện"));
            }
        }).start();
    }

    private void closeModal() {
        Stage stage = (Stage) btnCancel.getScene().getWindow();
        stage.close();
    }

    public void setEmployeeId(int employeeId) {
        this.employeeId = employeeId;
    }

    public void setParentController(DisciplineRewardTabController parentController) {
        this.parentController = parentController;
    }
}