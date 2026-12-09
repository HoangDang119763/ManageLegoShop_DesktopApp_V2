package com.legoshop.ui.component;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.util.Callback;

import java.util.Locale;

/**
 * Reusable pill-badge TableCell factories for status text and stock quantity columns.
 */
public final class StatusBadgeCell {
    private StatusBadgeCell() {
    }

    public static <S> Callback<TableColumn<S, String>, TableCell<S, String>> forStatus() {
        return column -> new TableCell<>() {
            private final Label pill = new Label();

            {
                pill.getStyleClass().add("badge");
                setAlignment(Pos.CENTER);
            }

            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null || item.isBlank()) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                pill.setText(item);
                pill.getStyleClass().removeAll("badge-success", "badge-warning", "badge-danger", "badge-neutral");
                pill.getStyleClass().add(resolveStatusClass(item));
                setText(null);
                setGraphic(pill);
            }
        };
    }

    public static <S> Callback<TableColumn<S, Integer>, TableCell<S, Integer>> forStock() {
        return column -> new TableCell<>() {
            private final Label pill = new Label();

            {
                pill.getStyleClass().add("badge");
                setAlignment(Pos.CENTER);
            }

            @Override
            protected void updateItem(Integer item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                pill.getStyleClass().removeAll("badge-success", "badge-warning", "badge-danger", "badge-neutral");
                if (item <= 0) {
                    pill.setText("Hết hàng");
                    pill.getStyleClass().add("badge-danger");
                } else if (item <= 5) {
                    pill.setText(String.valueOf(item));
                    pill.getStyleClass().add("badge-warning");
                } else {
                    pill.setText(String.valueOf(item));
                    pill.getStyleClass().add("badge-neutral");
                }
                setText(null);
                setGraphic(pill);
            }
        };
    }

    private static String resolveStatusClass(String statusText) {
        String normalized = statusText.toLowerCase(Locale.ROOT);
        if (normalized.contains("ngừng") || normalized.contains("hủy") || normalized.contains("khóa")
                || normalized.contains("vô hiệu") || normalized.contains("hết") || normalized.contains("nghỉ")) {
            return "badge-danger";
        }
        if (normalized.contains("chờ") || normalized.contains("tạm") || normalized.contains("sắp")) {
            return "badge-warning";
        }
        if (normalized.contains("đang") || normalized.contains("hoạt động") || normalized.contains("hoàn thành")
                || normalized.contains("kích hoạt") || normalized.contains("áp dụng")) {
            return "badge-success";
        }
        return "badge-neutral";
    }
}
