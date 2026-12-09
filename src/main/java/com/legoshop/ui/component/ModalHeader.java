package com.legoshop.ui.component;

import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcon;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

/**
 * Reusable header bar for modal dialogs with title and close button.
 */
public class ModalHeader extends HBox {
    private final Label titleLabel = new Label();
    private final Button closeButton = new Button();

    public ModalHeader() {
        getStyleClass().add("modal-header");
        setAlignment(Pos.CENTER_LEFT);
        setSpacing(10);

        titleLabel.getStyleClass().add("modal-title");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        FontAwesomeIcon closeIcon = new FontAwesomeIcon();
        closeIcon.setGlyphName("CLOSE");
        closeIcon.setSize("1.2em");
        closeIcon.getStyleClass().add("modal-close-icon");

        closeButton.setGraphic(closeIcon);
        closeButton.getStyleClass().add("modal-close-btn");
        closeButton.setFocusTraversable(false);

        getChildren().addAll(titleLabel, spacer, closeButton);
    }

    public String getTitle() {
        return titleLabel.getText();
    }

    public void setTitle(String title) {
        titleLabel.setText(title);
    }

    public Label getTitleLabel() {
        return titleLabel;
    }

    public Button getCloseButton() {
        return closeButton;
    }
}
