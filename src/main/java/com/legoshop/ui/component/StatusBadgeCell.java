package com.legoshop.ui.component;

import com.legoshop.util.AppMessages;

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
                    pill.setText(AppMessages.text("ui.statusbadgecell.out.of.stock"));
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
        if (normalized.contains(AppMessages.text("ui.statusbadgecell.message.6")) || normalized.contains(AppMessages.text("ui.statusbadgecell.cancel")) || normalized.contains(AppMessages.text("ui.statusbadgecell.message.3"))
                || normalized.contains(AppMessages.text("ui.statusbadgecell.message.9")) || normalized.contains(AppMessages.text("ui.statusbadgecell.message")) || normalized.contains(AppMessages.text("ui.statusbadgecell.message.5"))) {
            return "badge-danger";
        }
        if (normalized.contains(AppMessages.text("ui.statusbadgecell.for")) || normalized.contains(AppMessages.text("ui.statusbadgecell.message.8")) || normalized.contains(AppMessages.text("ui.statusbadgecell.message.7"))) {
            return "badge-warning";
        }
        if (normalized.contains(AppMessages.text("ui.statusbadgecell.in.progress")) || normalized.contains(AppMessages.text("ui.statusbadgecell.active")) || normalized.contains(AppMessages.text("ui.statusbadgecell.message.2"))
                || normalized.contains(AppMessages.text("ui.statusbadgecell.message.4")) || normalized.contains(AppMessages.text("ui.statusbadgecell.correct"))) {
            return "badge-success";
        }
        return "badge-neutral";
    }
}
