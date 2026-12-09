package com.legoshop.ui.component;

import com.legoshop.ui.UiUtils;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.OverrunStyle;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.io.File;

/**
 * Reusable POS product card used in both SellingProductController and ImportProductController.
 */
public class ProductCard extends HBox {

    public ProductCard(String id, String name, String imageUrl, String statusName,
                       String statusDescription, int stockQuantity, String formattedPrice,
                       Runnable onClick) {
        getStyleClass().add("pos-product-card");
        setSpacing(10);
        setMinHeight(112);
        setPrefHeight(112);
        setMaxWidth(Double.MAX_VALUE);

        StackPane thumbBox = new StackPane();
        thumbBox.getStyleClass().add("pos-product-thumb");
        thumbBox.setMinSize(84, 84);
        thumbBox.setPrefSize(84, 84);
        thumbBox.setMaxSize(84, 84);
        thumbBox.setAlignment(Pos.CENTER);

        if (imageUrl != null && !imageUrl.isEmpty()) {
            try {
                File imageFile = new File(imageUrl);
                if (imageFile.exists()) {
                    ImageView imageView = new ImageView(new Image(imageFile.toURI().toString(), 78, 78, true, true));
                    imageView.setFitWidth(76);
                    imageView.setFitHeight(76);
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

        VBox content = new VBox(4);
        content.setMinWidth(0);
        HBox.setHgrow(content, Priority.ALWAYS);

        HBox topRow = new HBox(6);
        topRow.setAlignment(Pos.CENTER_LEFT);

        Label idBadge = new Label("#" + id);
        idBadge.getStyleClass().add("pos-product-id");

        Label statusBadge = new Label(statusDescription != null ? statusDescription : "N/A");
        statusBadge.getStyleClass().addAll("pos-product-badge", resolveStatusStyle(statusName));
        statusBadge.setTextOverrun(OverrunStyle.ELLIPSIS);

        topRow.getChildren().addAll(idBadge, statusBadge);

        Label nameLabel = new Label(name != null ? name : "");
        nameLabel.getStyleClass().add("pos-product-name");
        nameLabel.setWrapText(false);
        nameLabel.setTextOverrun(OverrunStyle.ELLIPSIS);
        nameLabel.setMaxWidth(Double.MAX_VALUE);
        UiUtils.gI().addTooltipToLabel(nameLabel, 18);

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        HBox bottomRow = new HBox(6);
        bottomRow.setAlignment(Pos.BOTTOM_LEFT);

        Label stockLabel = new Label("Kho: " + stockQuantity);
        stockLabel.getStyleClass().add("pos-product-stock");
        if (stockQuantity <= 0) {
            stockLabel.getStyleClass().add("pos-product-stock-out");
        } else if (stockQuantity <= 5) {
            stockLabel.getStyleClass().add("pos-product-stock-low");
        }

        Region priceSpacer = new Region();
        HBox.setHgrow(priceSpacer, Priority.ALWAYS);

        Label priceLabel = new Label(formattedPrice != null ? formattedPrice : "0");
        priceLabel.getStyleClass().add("pos-product-price");
        UiUtils.gI().addTooltipToLabel(priceLabel, 10);

        bottomRow.getChildren().addAll(stockLabel, priceSpacer, priceLabel);

        content.getChildren().addAll(topRow, nameLabel, spacer, bottomRow);
        getChildren().addAll(thumbBox, content);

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
