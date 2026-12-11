package com.legoshop.ui.component;

import com.legoshop.util.AppMessages;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Bounds;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollBar;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Popup;
import javafx.stage.Window;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/**
 * Reusable searchable + scrollable + 20-item lazy-loading dropdown enhancer for JavaFX {@link ComboBox}.
 *
 * <ul>
 *   <li>Caps popup height with a smooth vertical scrollbar so long lists never overflow.</li>
 *   <li>Embeds a {@link SearchField} at the top of the popup with debounce.</li>
 *   <li>Loads 20 records per page and automatically loads the next 20 when scrolling near the bottom.</li>
 *   <li>Works with both DB-paged fetchers ({@link #attachPaged}) and in-memory lists ({@link #attach}).</li>
 * </ul>
 */
public final class SearchableDropdown<T> {
    public static final int DEFAULT_PAGE_SIZE = 20;
    private static final double POPUP_LIST_MAX_HEIGHT = 220.0;
    private static final double POPUP_MIN_WIDTH = 230.0;

    public record PageSlice<T>(List<T> items, int totalCount, boolean hasMore) {
        public PageSlice(List<T> items, boolean hasMore) {
            this(items, -1, hasMore);
        }
    }

    @FunctionalInterface
    public interface PagedFetcher<T> {
        PageSlice<T> fetch(String keyword, int pageIndex, int pageSize);
    }

    private final ComboBox<T> comboBox;
    private final T pinnedFirstItem;
    private final Function<T, String> labelExtractor;
    private final PagedFetcher<T> fetcher;
    private final int pageSize;

    private final Popup popup = new Popup();
    private final VBox popupRoot = new VBox(8);
    private final SearchField searchField = new SearchField();
    private final ListView<T> listView = new ListView<>();
    private final ObservableList<T> displayedItems = FXCollections.observableArrayList();
    private final HBox loadingFooter = new HBox(8);
    private final HBox statusFooter = new HBox(6);
    private final Label statusLabel = new Label();
    private final Label emptyLabel = new Label(AppMessages.text("ui.searchabledropdown.not.found"));
    private final PauseTransition searchDebounce = new PauseTransition(Duration.millis(250));

    private int currentPage = 0;
    private int loadedItemCount = 0;
    private int totalItemCount = -1;
    private boolean hasMore = true;
    private boolean loading = false;
    private boolean scrollHooked = false;
    private long requestGeneration = 0;
    private T temporaryComboItem;

    private SearchableDropdown(ComboBox<T> comboBox, T pinnedFirstItem, Function<T, String> labelExtractor,
            PagedFetcher<T> fetcher, int pageSize) {
        this.comboBox = Objects.requireNonNull(comboBox, "comboBox");
        this.pinnedFirstItem = pinnedFirstItem;
        this.labelExtractor = labelExtractor != null ? labelExtractor : item -> item == null ? "" : item.toString();
        this.fetcher = Objects.requireNonNull(fetcher, "fetcher");
        this.pageSize = pageSize > 0 ? pageSize : DEFAULT_PAGE_SIZE;

        buildPopup();
        bindComboBox();
    }

    /**
     * Attaches a DB-backed, 20-item lazy-loaded searchable dropdown to {@code comboBox}.
     */
    public static <T> SearchableDropdown<T> attachPaged(ComboBox<T> comboBox, T pinnedFirstItem,
            Function<T, String> labelExtractor, PagedFetcher<T> fetcher) {
        return new SearchableDropdown<>(comboBox, pinnedFirstItem, labelExtractor, fetcher, DEFAULT_PAGE_SIZE);
    }

    /**
     * Attaches a searchable, 20-item chunked lazy-loading dropdown backed by the items currently in {@code comboBox}.
     */
    public static <T> SearchableDropdown<T> attach(ComboBox<T> comboBox, Function<T, String> labelExtractor) {
        Function<T, String> extractor = labelExtractor != null ? labelExtractor : item -> item == null ? "" : item.toString();
        final List<T> liveSnapshot = new ArrayList<>(comboBox.getItems());
        PagedFetcher<T> memoryFetcher = (keyword, pageIndex, pageSize) -> {
            String kw = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
            List<T> filtered = new ArrayList<>();
            List<T> current;
            synchronized (liveSnapshot) {
                current = new ArrayList<>(liveSnapshot);
            }
            for (T item : current) {
                if (item == null) {
                    continue;
                }
                if (kw.isEmpty()) {
                    filtered.add(item);
                } else {
                    String text = extractor.apply(item);
                    if (text != null && text.toLowerCase(Locale.ROOT).contains(kw)) {
                        filtered.add(item);
                    }
                }
            }
            int from = pageIndex * pageSize;
            if (from >= filtered.size()) {
                return new PageSlice<>(List.of(), false);
            }
            int to = Math.min(from + pageSize, filtered.size());
            return new PageSlice<>(filtered.subList(from, to), filtered.size(), to < filtered.size());
        };
        SearchableDropdown<T> dropdown = new SearchableDropdown<>(comboBox, null, extractor, memoryFetcher, DEFAULT_PAGE_SIZE);
        dropdown.onBeforeOpen = () -> {
            synchronized (liveSnapshot) {
                liveSnapshot.clear();
                liveSnapshot.addAll(comboBox.getItems());
            }
        };
        return dropdown;
    }

    private Runnable onBeforeOpen;

    private void buildPopup() {
        popup.setAutoHide(true);
        popup.setHideOnEscape(true);
        popup.setAutoFix(true);

        popupRoot.getStyleClass().addAll("root", "dropdown-popup");
        String themeCss = getClass().getResource("/css/theme.css") != null
                ? getClass().getResource("/css/theme.css").toExternalForm()
                : null;
        if (themeCss != null) {
            popupRoot.getStylesheets().add(themeCss);
            popup.getScene().getStylesheets().add(themeCss);
        }

        searchField.setPromptText(AppMessages.text("ui.searchabledropdown.search"));
        searchField.setPrefWidth(POPUP_MIN_WIDTH);
        searchField.setMinHeight(34);
        searchField.setPrefHeight(34);

        listView.setItems(displayedItems);
        listView.getStyleClass().add("dropdown-list");
        listView.setMaxHeight(POPUP_LIST_MAX_HEIGHT);
        listView.setPrefHeight(POPUP_LIST_MAX_HEIGHT);
        emptyLabel.getStyleClass().add("dropdown-empty-label");
        listView.setPlaceholder(emptyLabel);

        listView.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    setText(labelExtractor.apply(item));
                    setGraphic(null);
                }
            }
        });

        listView.setOnMouseClicked(event -> {
            T selected = listView.getSelectionModel().getSelectedItem();
            if (selected != null) {
                selectItem(selected);
            }
        });

        listView.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                T selected = listView.getSelectionModel().getSelectedItem();
                if (selected != null) {
                    selectItem(selected);
                }
                event.consume();
            } else if (event.getCode() == KeyCode.ESCAPE) {
                popup.hide();
                event.consume();
            }
        });

        ProgressIndicator spinner = new ProgressIndicator();
        spinner.setPrefSize(16, 16);
        Label loadingText = new Label(AppMessages.text("ui.searchabledropdown.loading.add"));
        loadingText.getStyleClass().add("dropdown-loading-label");
        loadingFooter.setAlignment(Pos.CENTER);
        loadingFooter.getStyleClass().add("dropdown-loading-footer");
        loadingFooter.getChildren().addAll(spinner, loadingText);
        loadingFooter.setVisible(false);
        loadingFooter.setManaged(false);

        statusLabel.getStyleClass().add("dropdown-status-label");
        statusFooter.setAlignment(Pos.CENTER);
        statusFooter.getStyleClass().add("dropdown-status-footer");
        statusFooter.getChildren().add(statusLabel);
        statusFooter.setVisible(false);
        statusFooter.setManaged(false);

        popupRoot.getChildren().addAll(searchField, listView, loadingFooter, statusFooter);
        popup.getContent().add(popupRoot);

        searchDebounce.setOnFinished(e -> resetAndLoad());
        searchField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (popup.isShowing()) {
                searchDebounce.playFromStart();
            }
        });
        searchField.getTextField().setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.DOWN && !displayedItems.isEmpty()) {
                listView.requestFocus();
                listView.getSelectionModel().selectFirst();
                event.consume();
            } else if (event.getCode() == KeyCode.ENTER && !displayedItems.isEmpty()) {
                selectItem(displayedItems.getFirst());
                event.consume();
            } else if (event.getCode() == KeyCode.ESCAPE) {
                popup.hide();
                event.consume();
            }
        });
    }

    private static final String ATTACHED_KEY = "com.legoshop.ui.SearchableDropdown.attached";

    private void bindComboBox() {
        if (Boolean.TRUE.equals(comboBox.getProperties().put(ATTACHED_KEY, Boolean.TRUE))) {
            return;
        }
        // Ensure selected value renders cleanly even if loaded lazily
        if (comboBox.getButtonCell() == null) {
            comboBox.setButtonCell(new ListCell<>() {
                @Override
                protected void updateItem(T item, boolean empty) {
                    super.updateItem(item, empty);
                    setText(empty || item == null ? comboBox.getPromptText() : labelExtractor.apply(item));
                }
            });
        }

        // Suppress native ComboBox popup if anything tries to open it directly
        comboBox.showingProperty().addListener((obs, wasShowing, isShowing) -> {
            if (isShowing) {
                Platform.runLater(comboBox::hide);
            }
        });

        // Intercept all mouse clicks on ComboBox so native popup never opens
        comboBox.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            if (comboBox.isDisabled() || comboBox.isMouseTransparent()) {
                return;
            }
            event.consume();
            comboBox.hide();
            if (popup.isShowing()) {
                popup.hide();
            } else {
                openPopup();
            }
        });
        comboBox.addEventFilter(MouseEvent.MOUSE_RELEASED, event -> {
            if (!comboBox.isDisabled() && !comboBox.isMouseTransparent()) {
                event.consume();
            }
        });
        comboBox.addEventFilter(MouseEvent.MOUSE_CLICKED, event -> {
            if (!comboBox.isDisabled() && !comboBox.isMouseTransparent()) {
                event.consume();
            }
        });

        comboBox.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (comboBox.isDisabled()) {
                return;
            }
            if (event.getCode() == KeyCode.SPACE || event.getCode() == KeyCode.ENTER || event.getCode() == KeyCode.DOWN) {
                event.consume();
                if (!popup.isShowing()) {
                    openPopup();
                }
            }
        });
    }

    private void openPopup() {
        if (comboBox.getScene() == null || comboBox.getScene().getWindow() == null) {
            return;
        }
        Window window = comboBox.getScene().getWindow();
        double width = Math.max(comboBox.getWidth(), POPUP_MIN_WIDTH);
        popupRoot.setPrefWidth(width);
        popupRoot.setMinWidth(width);

        Bounds bounds = comboBox.localToScreen(comboBox.getBoundsInLocal());
        if (bounds == null) {
            return;
        }

        if (onBeforeOpen != null) {
            onBeforeOpen.run();
        }
        searchField.clear();
        popup.show(window, bounds.getMinX(), bounds.getMaxY() + 4);
        resetAndLoad();

        Platform.runLater(() -> {
            hookScrollBar();
            searchField.getTextField().requestFocus();
        });
    }

    private void hookScrollBar() {
        if (scrollHooked) {
            return;
        }
        for (Node node : listView.lookupAll(".scroll-bar")) {
            if (node instanceof ScrollBar scrollBar && scrollBar.getOrientation() == Orientation.VERTICAL) {
                scrollBar.valueProperty().addListener((obs, oldVal, newVal) -> {
                    if (newVal.doubleValue() >= 0.85 && hasMore && !loading) {
                        loadNextPage();
                    }
                });
                scrollHooked = true;
                break;
            }
        }
    }

    private void resetAndLoad() {
        searchDebounce.stop();
        currentPage = 0;
        loadedItemCount = 0;
        totalItemCount = -1;
        hasMore = true;
        displayedItems.clear();
        updateStatusFooter();
        loadNextPage();
    }

    private void loadNextPage() {
        if (loading || !hasMore) {
            return;
        }
        loading = true;
        setLoadingFooterVisible(true);
        final int pageToLoad = currentPage;
        final String keyword = searchField.getText() == null ? "" : searchField.getText().trim();
        final long gen = ++requestGeneration;

        CompletableFuture.supplyAsync(() -> fetcher.fetch(keyword, pageToLoad, pageSize))
                .whenComplete((slice, error) -> Platform.runLater(() -> {
                    if (gen != requestGeneration) {
                        return;
                    }
                    loading = false;
                    setLoadingFooterVisible(false);

                    if (error != null || slice == null) {
                        hasMore = false;
                        return;
                    }

                    if (pageToLoad == 0 && pinnedFirstItem != null && keyword.isEmpty()) {
                        displayedItems.add(pinnedFirstItem);
                    }
                    if (slice.items() != null && !slice.items().isEmpty()) {
                        displayedItems.addAll(slice.items());
                        loadedItemCount += slice.items().size();
                    }
                    if (slice.totalCount() >= 0) {
                        totalItemCount = slice.totalCount();
                    }
                    hasMore = slice.hasMore();
                    currentPage = pageToLoad + 1;
                    updateStatusFooter();

                    // Dynamically size list height up to POPUP_LIST_MAX_HEIGHT so short lists look tidy
                    double idealHeight = Math.min(POPUP_LIST_MAX_HEIGHT, Math.max(48.0, displayedItems.size() * 34.0 + 6.0));
                    listView.setPrefHeight(idealHeight);

                    // Highlight currently selected item if visible
                    T currentValue = comboBox.getValue();
                    if (currentValue != null && pageToLoad == 0) {
                        listView.getSelectionModel().select(currentValue);
                    }

                    Platform.runLater(this::hookScrollBar);
                }));
    }

    private void selectItem(T item) {
        // The popup has its own list. JavaFX's button cell needs a valid
        // ComboBox index to display a selection fetched from the database.
        T previousTemporaryItem = temporaryComboItem;
        if (!comboBox.getItems().contains(item)) {
            comboBox.getItems().add(item);
            temporaryComboItem = item;
        } else if (!Objects.equals(previousTemporaryItem, item)) {
            temporaryComboItem = null;
        }
        comboBox.setValue(item);
        if (previousTemporaryItem != null && !Objects.equals(previousTemporaryItem, item)) {
            comboBox.getItems().remove(previousTemporaryItem);
        }
        popup.hide();
    }

    private void setLoadingFooterVisible(boolean visible) {
        loadingFooter.setVisible(visible);
        loadingFooter.setManaged(visible);
    }

    private void updateStatusFooter() {
        if (loadedItemCount <= 0 && totalItemCount <= 0) {
            statusFooter.setVisible(false);
            statusFooter.setManaged(false);
            return;
        }
        String countText = totalItemCount >= 0
                ? AppMessages.text("ui.searchabledropdown.display") + loadedItemCount + " / " + totalItemCount
                : AppMessages.text("ui.searchabledropdown.loaded") + loadedItemCount + AppMessages.text("ui.searchabledropdown.message");
        if (hasMore) {
            countText += AppMessages.text("ui.searchabledropdown.load.add");
        }
        statusLabel.setText(countText);
        statusFooter.setVisible(true);
        statusFooter.setManaged(true);
    }
}
