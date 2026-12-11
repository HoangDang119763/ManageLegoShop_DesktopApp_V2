package com.legoshop.ui.component;

import com.legoshop.util.AppMessages;

import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcon;
import javafx.beans.DefaultProperty;
import javafx.collections.ObservableList;
import javafx.geometry.Bounds;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Popup;
import javafx.stage.Screen;

import java.net.URL;

/**
 * Reusable Filter button that opens a clean floating popover containing all
 * filter controls.
 * Supports declarative FXML children via {@code @DefaultProperty("items")} so
 * existing
 * {@code fx:id} filter controls and controller listeners work without changes.
 */
@DefaultProperty("items")
public class FilterPopoverButton extends Button {

    private final VBox itemsContainer = new VBox(12);
    private final Popup popup = new Popup();
    private final VBox popupRoot = new VBox(12);
    private final Label titleLabel = new Label(AppMessages.text("ui.filterpopoverbutton.filter"));
    private double popoverWidth = 300.0;

    public FilterPopoverButton() {
        setText(AppMessages.text("ui.filterpopoverbutton.filter"));
        setMinHeight(36.0);
        setPrefHeight(36.0);
        setMnemonicParsing(false);
        getStyleClass().addAll("btn", "btn-neutral", "filter-trigger-btn");

        FontAwesomeIcon icon = new FontAwesomeIcon();
        icon.setGlyphName("SLIDERS");
        icon.setSize("1.05em");
        icon.getStyleClass().add("btn-icon");
        setGraphic(icon);

        buildPopover();
        setOnAction(e -> togglePopover());
    }

    private void buildPopover() {
        popupRoot.getStyleClass().addAll("root", "filter-popover");
        popupRoot.setMinWidth(270);
        popupRoot.setPrefWidth(popoverWidth);
        popupRoot.setMaxWidth(360);

        HBox header = new HBox(8);
        header.setAlignment(Pos.CENTER_LEFT);

        FontAwesomeIcon headerIcon = new FontAwesomeIcon();
        headerIcon.setGlyphName("FILTER");
        headerIcon.setSize("1.05em");
        headerIcon.setFill(Color.web("#0D7377"));

        titleLabel.getStyleClass().add("filter-popover-title");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button closeBtn = new Button();
        closeBtn.setMnemonicParsing(false);
        closeBtn.setFocusTraversable(false);
        closeBtn.getStyleClass().add("filter-popover-close");
        FontAwesomeIcon closeIcon = new FontAwesomeIcon();
        closeIcon.setGlyphName("CLOSE");
        closeIcon.setSize("0.95em");
        closeIcon.setFill(Color.web("#64748B"));
        closeBtn.setGraphic(closeIcon);
        closeBtn.setOnAction(e -> popup.hide());

        header.getChildren().addAll(headerIcon, titleLabel, spacer, closeBtn);

        Region divider = new Region();
        divider.getStyleClass().add("pos-divider");

        itemsContainer.setFillWidth(true);

        ScrollPane scrollPane = new ScrollPane(itemsContainer);
        scrollPane.setFitToWidth(true);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        final double maxScrollHeight = 360.0;
        scrollPane.setMaxHeight(maxScrollHeight);
        scrollPane.getStyleClass().add("pos-grid-scroll");

        // Size viewport to content height (up to maxScrollHeight) so the vertical
        // scrollbar only appears when content actually exceeds maxScrollHeight.
        itemsContainer.heightProperty().addListener((obs, oldH, newH) -> {
            double h = newH != null ? newH.doubleValue() : 0;
            boolean needsScroll = h > maxScrollHeight;
            scrollPane.setVbarPolicy(needsScroll ? ScrollPane.ScrollBarPolicy.AS_NEEDED : ScrollPane.ScrollBarPolicy.NEVER);
            scrollPane.setPrefViewportHeight(Math.min(h, maxScrollHeight));
            if (popup.isShowing()) {
                popup.sizeToScene();
            }
        });

        HBox footer = new HBox(8);
        footer.setAlignment(Pos.CENTER_RIGHT);
        footer.getStyleClass().add("filter-popover-footer");

        Button doneBtn = new Button(AppMessages.text("ui.filterpopoverbutton.message"));
        doneBtn.setMnemonicParsing(false);
        doneBtn.getStyleClass().addAll("btn", "btn-primary");
        doneBtn.setMinHeight(32);
        doneBtn.setPrefHeight(32);
        doneBtn.setOnAction(e -> popup.hide());
        footer.getChildren().add(doneBtn);

        popupRoot.getChildren().addAll(header, divider, scrollPane, footer);

        popup.getContent().add(popupRoot);
        popup.setAutoHide(true);
        popup.setHideOnEscape(true);
        popup.setAutoFix(true);

        URL themeUrl = getClass().getResource("/css/theme.css");
        if (themeUrl != null) {
            String css = themeUrl.toExternalForm();
            popupRoot.getStylesheets().add(css);
            popup.getScene().getStylesheets().add(css);
        }
        popup.getScene().setFill(Color.TRANSPARENT);
    }

    public ObservableList<Node> getItems() {
        return itemsContainer.getChildren();
    }

    public double getPopoverWidth() {
        return popoverWidth;
    }

    public void setPopoverWidth(double popoverWidth) {
        this.popoverWidth = popoverWidth;
        popupRoot.setPrefWidth(popoverWidth);
    }

    public String getPopoverTitle() {
        return titleLabel.getText();
    }

    public void setPopoverTitle(String title) {
        if (title != null && !title.isBlank()) {
            titleLabel.setText(title);
        }
    }

    public void hidePopover() {
        if (popup.isShowing()) {
            popup.hide();
        }
    }

    private void togglePopover() {
        if (popup.isShowing()) {
            popup.hide();
            return;
        }
        if (getScene() == null || getScene().getWindow() == null) {
            return;
        }
        Bounds bounds = localToScreen(getBoundsInLocal());
        if (bounds == null) {
            return;
        }

        double x = bounds.getMinX();
        double y = bounds.getMaxY() + 6;

        Screen screen = Screen.getScreensForRectangle(bounds.getMinX(), bounds.getMinY(),
                bounds.getWidth(), bounds.getHeight()).stream().findFirst().orElse(Screen.getPrimary());
        double maxX = screen.getVisualBounds().getMaxX() - popoverWidth - 12;
        if (x > maxX) {
            x = Math.max(screen.getVisualBounds().getMinX() + 12, maxX);
        }

        popup.show(this, x, y);
    }
}
