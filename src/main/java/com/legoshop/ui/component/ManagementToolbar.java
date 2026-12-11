package com.legoshop.ui.component;

import com.legoshop.util.AppMessages;

import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcon;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;

/**
 * Reusable CRUD action toolbar (Thêm / Sửa / Xóa) with clear visual hierarchy:
 * Primary (Thêm), Secondary (Sửa), Danger (Xóa).
 */
public class ManagementToolbar extends HBox {
    private final Button addButton = button(AppMessages.text("ui.managementtoolbar.add"), "PLUS", "btn-primary");
    private final Button editButton = button(AppMessages.text("ui.managementtoolbar.edit"), "PENCIL", "btn-secondary");
    private final Button deleteButton = button(AppMessages.text("ui.managementtoolbar.delete"), "TRASH", "btn-danger");

    public ManagementToolbar() {
        setAlignment(Pos.CENTER_RIGHT);
        setSpacing(8);
        getChildren().addAll(addButton, editButton, deleteButton);
    }

    public Button getAddButton() {
        return addButton;
    }

    public Button getEditButton() {
        return editButton;
    }

    public Button getDeleteButton() {
        return deleteButton;
    }

    private static Button button(String text, String glyph, String variantClass) {
        Button button = new Button(text);
        button.getStyleClass().addAll("btn", variantClass);
        button.setMinHeight(36);
        button.setPrefHeight(36);
        button.setMinWidth(88);

        FontAwesomeIcon icon = new FontAwesomeIcon();
        icon.setGlyphName(glyph);
        icon.setSize("1.05em");
        icon.getStyleClass().add("btn-icon");
        button.setGraphic(icon);
        return button;
    }
}
