package com.legoshop.ui.component;

import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcon;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;

public class ManagementToolbar extends HBox {
    private final Button addButton = button("Thêm", "PLUS_SQUARE");
    private final Button editButton = button("Sửa", "EDIT");
    private final Button deleteButton = button("Xóa", "TRASH");

    public ManagementToolbar() {
        setAlignment(Pos.CENTER_RIGHT);
        setSpacing(10);
        setPrefHeight(46);
        getChildren().addAll(addButton, editButton, deleteButton);
    }

    public Button getAddButton() { return addButton; }
    public Button getEditButton() { return editButton; }
    public Button getDeleteButton() { return deleteButton; }

    private static Button button(String text, String glyph) {
        Button button = new Button(text);
        button.getStyleClass().add("action-btn");
        button.setPrefSize(92, 34);
        button.setStyle("-fx-font-size: 14px;");
        FontAwesomeIcon icon = new FontAwesomeIcon();
        icon.setGlyphName(glyph);
        icon.setSize("1.2em");
        icon.getStyleClass().add("action-icon");
        button.setGraphic(icon);
        return button;
    }
}
