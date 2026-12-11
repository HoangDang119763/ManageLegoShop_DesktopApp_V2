package com.legoshop.ui.component;

import com.legoshop.util.AppMessages;

import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcon;
import javafx.beans.property.StringProperty;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;

/**
 * Reusable search input with leading search icon, focus ring, and quick-clear button.
 * Usable directly in FXML with {@code promptText="..."} and exposes {@link #getTextField()}.
 */
public class SearchField extends HBox {
    private final TextField textField = new TextField();
    private final Button clearButton = new Button();

    public SearchField() {
        getStyleClass().add("search-field");
        setAlignment(Pos.CENTER_LEFT);
        setPrefWidth(260);
        setMinHeight(36);
        setPrefHeight(36);

        FontAwesomeIcon searchIcon = new FontAwesomeIcon();
        searchIcon.setGlyphName("SEARCH");
        searchIcon.setSize("1.1em");
        searchIcon.getStyleClass().add("search-field-icon");

        textField.getStyleClass().add("search-field-input");
        textField.setPromptText(AppMessages.text("ui.searchabledropdown.search"));
        HBox.setHgrow(textField, Priority.ALWAYS);

        FontAwesomeIcon clearIcon = new FontAwesomeIcon();
        clearIcon.setGlyphName("TIMES");
        clearIcon.setSize("0.95em");
        clearIcon.getStyleClass().add("search-field-clear-icon");

        clearButton.setGraphic(clearIcon);
        clearButton.getStyleClass().add("search-field-clear");
        clearButton.setFocusTraversable(false);
        clearButton.setVisible(false);
        clearButton.setManaged(false);
        clearButton.setOnAction(e -> {
            textField.clear();
            textField.requestFocus();
        });

        textField.textProperty().addListener((obs, oldVal, newVal) -> {
            boolean hasText = newVal != null && !newVal.isEmpty();
            clearButton.setVisible(hasText);
            clearButton.setManaged(hasText);
        });

        textField.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
            if (isFocused) {
                if (!getStyleClass().contains("search-field-focused")) {
                    getStyleClass().add("search-field-focused");
                }
            } else {
                getStyleClass().remove("search-field-focused");
            }
        });

        getChildren().addAll(searchIcon, textField, clearButton);
    }

    public TextField getTextField() {
        return textField;
    }

    public String getPromptText() {
        return textField.getPromptText();
    }

    public void setPromptText(String promptText) {
        textField.setPromptText(promptText);
    }

    public StringProperty promptTextProperty() {
        return textField.promptTextProperty();
    }

    public String getText() {
        return textField.getText();
    }

    public void setText(String text) {
        textField.setText(text);
    }

    public StringProperty textProperty() {
        return textField.textProperty();
    }

    public void clear() {
        textField.clear();
    }
}
