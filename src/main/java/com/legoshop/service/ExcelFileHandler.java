package com.legoshop.service;

import com.legoshop.util.AppMessages;

import com.legoshop.ui.notification.NotificationUtils;
import org.apache.poi.ss.usermodel.Workbook;

import java.awt.*;
import java.io.*;
import java.nio.channels.FileChannel;

/**
 * Xử lý tất cả file operations: lock, save, open
 * Mục đích: Loại bỏ code lặp lại trong Excel exports
 */
public class ExcelFileHandler {

    /**
     * Kiểm tra xem file có bị lock (đang mở) không
     */
    public boolean isFileLocked(File file) {
        if (!file.exists()) {
            return false;
        }

        try (RandomAccessFile raf = new RandomAccessFile(file, "rw");
                FileChannel channel = raf.getChannel()) {
            try {
                channel.lock();
                return false; // File không bị lock
            } catch (IOException e) {
                return true; // File bị lock
            }
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * Lưu workbook vào file và mở nó
     */
    public void saveAndOpenFile(String fileName, Workbook workbook, boolean showSuccess) {
        File file = new File(fileName);
        saveAndOpenFile(file, workbook, showSuccess);
    }

    /**
     * Lưu workbook vào file được chọn và mở nó
     */
    public void saveAndOpenFile(File file, Workbook workbook, boolean showSuccess) {
        if (file == null) {
            try {
                workbook.close();
            } catch (IOException ignored) {
            }
            return;
        }

        // Kiểm tra nếu file đang mở
        if (file.exists() && isFileLocked(file)) {
            System.err.println("File đang được mở. Vui lòng đóng file trước khi xuất.");
            NotificationUtils.showErrorAlert(
                    AppMessages.text("excel-file-handler.file-dang-duoc-mo-vui-long-dong-file"),
                    AppMessages.text("dialog.title"));
            try {
                workbook.close();
            } catch (IOException ignored) {
            }
            return;
        }

        try (FileOutputStream fos = new FileOutputStream(file)) {
            workbook.write(fos);
        } catch (IOException e) {
            NotificationUtils.showErrorAlert(AppMessages.text("excel-file-handler.khong-the-luu-file") + e.getMessage(), AppMessages.text("excel-file-handler.loi"));
        } finally {
            try {
                workbook.close();
            } catch (IOException ignored) {
            }
        }

        // Mở file sau khi lưu
        if (file.exists()) {
            try {
                if (showSuccess) {
                    NotificationUtils.showInfoAlert(AppMessages.text("excel-file-handler.xuat-file-excel-thanh-cong"), AppMessages.text("dialog.title"));
                }
                Desktop.getDesktop().open(file);
            } catch (IOException e) {
                System.err.println("Không thể mở file: " + e.getMessage());
            }
        }
    }

    /**
     * Overload: mặc định hiển thị success message
     */
    public void saveAndOpenFile(String fileName, Workbook workbook) {
        saveAndOpenFile(fileName, workbook, true);
    }

    public void saveAndOpenFile(File file, Workbook workbook) {
        saveAndOpenFile(file, workbook, true);
    }
}
