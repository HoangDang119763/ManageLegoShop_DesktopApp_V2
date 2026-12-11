package com.legoshop.ui.component;

import com.legoshop.util.AppMessages;

import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcon;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.util.Callback;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Reusable web-style inline icon action column for TableView rows (View / Edit / Delete / custom).
 * Supports both module-level permission checks and per-row visibility predicates.
 */
public final class RowActionCell {
    private RowActionCell() {
    }

    public static <S> Builder<S> builder() {
        return new Builder<>();
    }

    private record ActionSpec<S>(String glyph, String tooltip, String variantClass,
            Predicate<S> visibleWhen, Consumer<S> handler) {
    }

    public static final class Builder<S> {
        private final List<ActionSpec<S>> actions = new ArrayList<>();

        public Builder<S> onView(Consumer<S> handler) {
            return onView(true, item -> true, handler);
        }

        public Builder<S> onView(boolean permitted, Consumer<S> handler) {
            return onView(permitted, item -> true, handler);
        }

        public Builder<S> onView(boolean permitted, Predicate<S> visibleWhen, Consumer<S> handler) {
            if (permitted && handler != null) {
                actions.add(new ActionSpec<>("EYE", AppMessages.text("ui.rowactioncell.view.details"), "row-action-view",
                        visibleWhen != null ? visibleWhen : item -> true, handler));
            }
            return this;
        }

        public Builder<S> onEdit(Consumer<S> handler) {
            return onEdit(true, item -> true, handler);
        }

        public Builder<S> onEdit(boolean permitted, Consumer<S> handler) {
            return onEdit(permitted, item -> true, handler);
        }

        public Builder<S> onEdit(boolean permitted, Predicate<S> visibleWhen, Consumer<S> handler) {
            if (permitted && handler != null) {
                actions.add(new ActionSpec<>("PENCIL", AppMessages.text("ui.rowactioncell.edit"), "row-action-edit",
                        visibleWhen != null ? visibleWhen : item -> true, handler));
            }
            return this;
        }

        public Builder<S> onDelete(Consumer<S> handler) {
            return onDelete(true, item -> true, handler);
        }

        public Builder<S> onDelete(boolean permitted, Consumer<S> handler) {
            return onDelete(permitted, item -> true, handler);
        }

        public Builder<S> onDelete(boolean permitted, Predicate<S> visibleWhen, Consumer<S> handler) {
            if (permitted && handler != null) {
                actions.add(new ActionSpec<>("TRASH", AppMessages.text("ui.managementtoolbar.delete"), "row-action-delete",
                        visibleWhen != null ? visibleWhen : item -> true, handler));
            }
            return this;
        }

        public Builder<S> onCustom(boolean permitted, String glyph, String tooltip, String variantClass,
                Consumer<S> handler) {
            return onCustom(permitted, glyph, tooltip, variantClass, item -> true, handler);
        }

        public Builder<S> onCustom(boolean permitted, String glyph, String tooltip, String variantClass,
                Predicate<S> visibleWhen, Consumer<S> handler) {
            if (permitted && handler != null) {
                actions.add(new ActionSpec<>(glyph, tooltip, variantClass,
                        visibleWhen != null ? visibleWhen : item -> true, handler));
            }
            return this;
        }

        public boolean hasActions() {
            return !actions.isEmpty();
        }

        public Callback<TableColumn<S, Void>, TableCell<S, Void>> build() {
            List<ActionSpec<S>> snapshot = List.copyOf(actions);
            return column -> new TableCell<>() {
                private final HBox container = new HBox();
                private final List<Button> buttons = new ArrayList<>();

                {
                    container.getStyleClass().add("row-actions-box");
                    container.setAlignment(Pos.CENTER);
                    setAlignment(Pos.CENTER);

                    for (ActionSpec<S> spec : snapshot) {
                        Button btn = createIconButton(spec);
                        btn.setOnAction(event -> {
                            event.consume();
                            if (getTableRow() != null && getTableRow().getItem() != null) {
                                S item = getTableRow().getItem();
                                getTableView().getSelectionModel().select(getIndex());
                                spec.handler().accept(item);
                            }
                        });
                        buttons.add(btn);
                        container.getChildren().add(btn);
                    }
                }

                @Override
                protected void updateItem(Void item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || getTableRow() == null || getTableRow().getItem() == null || snapshot.isEmpty()) {
                        setGraphic(null);
                        return;
                    }
                    S rowItem = getTableRow().getItem();
                    boolean anyVisible = false;
                    for (int i = 0; i < snapshot.size(); i++) {
                        boolean show = snapshot.get(i).visibleWhen().test(rowItem);
                        Button btn = buttons.get(i);
                        btn.setVisible(show);
                        btn.setManaged(show);
                        if (show) {
                            anyVisible = true;
                        }
                    }
                    setGraphic(anyVisible ? container : null);
                }
            };
        }

        private static <S> Button createIconButton(ActionSpec<S> spec) {
            FontAwesomeIcon icon = new FontAwesomeIcon();
            icon.setGlyphName(spec.glyph());
            icon.setSize("1.15em");
            icon.getStyleClass().add("row-action-icon");

            Button btn = new Button();
            btn.setGraphic(icon);
            btn.getStyleClass().addAll("row-action-btn", spec.variantClass());
            btn.setFocusTraversable(false);

            if (spec.tooltip() != null && !spec.tooltip().isBlank()) {
                Tooltip tooltip = new Tooltip(spec.tooltip());
                tooltip.setShowDelay(Duration.millis(200));
                tooltip.setHideDelay(Duration.millis(50));
                btn.setTooltip(tooltip);
            }
            return btn;
        }
    }
}
