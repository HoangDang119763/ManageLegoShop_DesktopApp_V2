package com.legoshop.ui.component;

import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * Reusable page header with title, optional subtitle, and right-aligned action slot.
 * Usable directly in FXML:
 * <pre>
 * &lt;PageHeader title="Quản lý sản phẩm" subtitle="..."&gt;
 *     &lt;actions&gt;
 *         &lt;Button ... /&gt;
 *     &lt;/actions&gt;
 * &lt;/PageHeader&gt;
 * </pre>
 */
public class PageHeader extends HBox {
    private final Label titleLabel = new Label();
    private final Label subtitleLabel = new Label();
    private final HBox actionsBox = new HBox(8);

    public PageHeader() {
        getStyleClass().add("page-header");
        setAlignment(Pos.CENTER_LEFT);
        setSpacing(12);

        titleLabel.getStyleClass().add("page-title");
        subtitleLabel.getStyleClass().add("page-subtitle");
        subtitleLabel.setVisible(false);
        subtitleLabel.setManaged(false);

        VBox textGroup = new VBox(2, titleLabel, subtitleLabel);
        HBox.setHgrow(textGroup, Priority.ALWAYS);

        actionsBox.setAlignment(Pos.CENTER_RIGHT);

        getChildren().addAll(textGroup, actionsBox);
    }

    public ObservableList<Node> getActions() {
        return actionsBox.getChildren();
    }

    public String getTitle() {
        return titleLabel.getText();
    }

    public void setTitle(String title) {
        titleLabel.setText(title);
    }

    public String getSubtitle() {
        return subtitleLabel.getText();
    }

    public void setSubtitle(String subtitle) {
        subtitleLabel.setText(subtitle);
        boolean hasSubtitle = subtitle != null && !subtitle.isBlank();
        subtitleLabel.setVisible(hasSubtitle);
        subtitleLabel.setManaged(hasSubtitle);
    }

    public Label getTitleLabel() {
        return titleLabel;
    }

    public Label getSubtitleLabel() {
        return subtitleLabel;
    }
}
