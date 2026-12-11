package com.legoshop.ui.component;

import com.legoshop.util.AppMessages;

import com.legoshop.ui.UiUtils;
import javafx.geometry.Pos;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.OverrunStyle;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.io.File;
import java.util.function.Consumer;

/**
 * Reusable POS product card used in both SellingProductController and ImportProductController.
 */
public class ProductCard extends VBox {

    public ProductCard(String id, String name, String imageUrl, String statusName,
                       String statusDescription, int stockQuantity, String formattedPrice,
                       Runnable onClick) {
        this(id, name, imageUrl, statusName, statusDescription, stockQuantity, formattedPrice,
                false, null, onClick);
    }

    public ProductCard(String id, String name, String imageUrl, String statusName,
                       String statusDescription, int stockQuantity, String formattedPrice,
                       boolean selected, Consumer<Boolean> onSelectionChanged,
                       Runnable onClick) {
        getStyleClass().add("pos-product-card");
        if (selected) {
            getStyleClass().add("pos-product-card-selected");
        }
        setSpacing(8);
        setMinHeight(120);
        setPrefHeight(120);
        setMaxWidth(Double.MAX_VALUE);

        // Full-width header row: [CheckBox] + Product ID on left, Status badge on right
        HBox topRow = new HBox(6);
        topRow.setAlignment(Pos.CENTER_LEFT);
        topRow.setMinWidth(0);

        if (onSelectionChanged != null) {
            CheckBox cbSelect = new CheckBox();
            cbSelect.setSelected(selected);
            cbSelect.setFocusTraversable(false);
            cbSelect.getStyleClass().add("pos-card-checkbox");
            cbSelect.addEventFilter(MouseEvent.MOUSE_CLICKED, MouseEvent::consume);
            cbSelect.selectedProperty().addListener((obs, oldVal, newVal) -> {
                if (Boolean.TRUE.equals(newVal)) {
                    if (!getStyleClass().contains("pos-product-card-selected")) {
                        getStyleClass().add("pos-product-card-selected");
                    }
                } else {
                    getStyleClass().remove("pos-product-card-selected");
                }
                onSelectionChanged.accept(Boolean.TRUE.equals(newVal));
            });
            topRow.getChildren().add(cbSelect);
        }

        String displayId = "#" + (id != null ? id : "");
        Label idBadge = new Label(displayId);
        idBadge.getStyleClass().add("pos-product-id");
        idBadge.setTextOverrun(OverrunStyle.ELLIPSIS);
        idBadge.setMinWidth(Region.USE_PREF_SIZE);
        idBadge.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(idBadge, Priority.SOMETIMES);
        if (displayId.length() > 12) {
            idBadge.setMinWidth(0);
            Tooltip.install(idBadge, new Tooltip("Mã SP: " + displayId));
        }

        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);

        Label statusBadge = new Label(statusDescription != null ? statusDescription : "N/A");
        statusBadge.getStyleClass().addAll("pos-product-badge", resolveStatusStyle(statusName));
        statusBadge.setMinWidth(Region.USE_PREF_SIZE);
        statusBadge.setTextOverrun(OverrunStyle.ELLIPSIS);

        topRow.getChildren().addAll(idBadge, headerSpacer, statusBadge);

        // Body row: Thumbnail on left, Name + Stock/Price on right
        HBox bodyRow = new HBox(10);
        bodyRow.setAlignment(Pos.CENTER_LEFT);
        VBox.setVgrow(bodyRow, Priority.ALWAYS);

        StackPane thumbBox = new StackPane();
        thumbBox.getStyleClass().add("pos-product-thumb");
        thumbBox.setMinSize(68, 68);
        thumbBox.setPrefSize(68, 68);
        thumbBox.setMaxSize(68, 68);
        thumbBox.setAlignment(Pos.CENTER);

        if (imageUrl != null && !imageUrl.isEmpty()) {
            try {
                File imageFile = new File(imageUrl);
                if (imageFile.exists()) {
                    ImageView imageView = new ImageView(new Image(imageFile.toURI().toString(), 64, 64, true, true));
                    imageView.setFitWidth(62);
                    imageView.setFitHeight(62);
                    imageView.setPreserveRatio(true);
                    thumbBox.getChildren().add(imageView);
                } else {
                    thumbBox.getChildren().add(UiUtils.gI().createPlaceholderIcon());
                }
            } catch (Exception e) {
                thumbBox.getChildren().add(UiUtils.gI().createPlaceholderIcon());
            }
        } else {
            thumbBox.getChildren().add(UiUtils.gI().createPlaceholderIcon());
        }

        VBox infoBox = new VBox(4);
        infoBox.setMinWidth(0);
        HBox.setHgrow(infoBox, Priority.ALWAYS);

        Label nameLabel = new Label(name != null ? name : "");
        nameLabel.getStyleClass().add("pos-product-name");
        nameLabel.setWrapText(true);
        nameLabel.setMaxHeight(36);
        nameLabel.setTextOverrun(OverrunStyle.ELLIPSIS);
        nameLabel.setMaxWidth(Double.MAX_VALUE);
        UiUtils.gI().addTooltipToLabel(nameLabel, 24);

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        HBox bottomRow = new HBox(6);
        bottomRow.setAlignment(Pos.BOTTOM_LEFT);

        Label stockLabel = new Label(AppMessages.text("ui.productcard.warehouse") + stockQuantity);
        stockLabel.getStyleClass().add("pos-product-stock");
        stockLabel.setMinWidth(Region.USE_PREF_SIZE);
        if (stockQuantity <= 0) {
            stockLabel.getStyleClass().add("pos-product-stock-out");
        } else if (stockQuantity <= 5) {
            stockLabel.getStyleClass().add("pos-product-stock-low");
        }

        Region priceSpacer = new Region();
        HBox.setHgrow(priceSpacer, Priority.ALWAYS);

        Label priceLabel = new Label(formattedPrice != null ? formattedPrice : "0");
        priceLabel.getStyleClass().add("pos-product-price");
        priceLabel.setMinWidth(Region.USE_PREF_SIZE);
        UiUtils.gI().addTooltipToLabel(priceLabel, 12);

        bottomRow.getChildren().addAll(stockLabel, priceSpacer, priceLabel);

        infoBox.getChildren().addAll(nameLabel, spacer, bottomRow);
        bodyRow.getChildren().addAll(thumbBox, infoBox);

        getChildren().addAll(topRow, bodyRow);

        if (onClick != null) {
            setOnMouseClicked(e -> onClick.run());
        }
    }

    private static String resolveStatusStyle(String statusName) {
        if (statusName == null) {
            return "badge-neutral";
        }
        return switch (statusName.toUpperCase()) {
            case "ACTIVE" -> "badge-success";
            case "SUSPENDED" -> "badge-warning";
            default -> "badge-neutral";
        };
    }
}
