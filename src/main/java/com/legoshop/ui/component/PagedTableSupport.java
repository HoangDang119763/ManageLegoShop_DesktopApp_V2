package com.legoshop.ui.component;

import com.legoshop.dto.BUSResult;
import com.legoshop.dto.PagedResponse;
import com.legoshop.dto.StatusDTO;
import com.legoshop.enums.PermissionKey;
import com.legoshop.ui.task.TaskUtil;
import javafx.animation.PauseTransition;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

/** Handles filter and page requests on the JavaFX application thread. */
public final class PagedTableSupport<T> {
    @FunctionalInterface
    public interface Query {
        BUSResult load(String keyword, int statusId, int pageIndex, int pageSize);
    }

    private final TableView<T> table;
    private final PaginationController pagination;
    private final StackPane overlay;
    private final int pageSize;
    private final PermissionKey permission;
    private final Query query;
    private final PauseTransition debounce = new PauseTransition(Duration.millis(500));

    private TextField search;
    private ComboBox<StatusDTO> statusFilter;
    private long generation;
    private boolean resetting;

    public PagedTableSupport(TableView<T> table, PaginationController pagination, StackPane overlay,
            int pageSize, PermissionKey permission, Query query) {
        this.table = table;
        this.pagination = pagination;
        this.overlay = overlay;
        this.pageSize = pageSize;
        this.permission = permission;
        this.query = query;
    }

    public void bindFilters(TextField search, ComboBox<StatusDTO> statusFilter) {
        this.search = search;
        this.statusFilter = statusFilter;
        pagination.init(0, pageSize, page -> load(page, true));
        debounce.setOnFinished(event -> firstPage(true));
        search.textProperty().addListener((observable, previous, current) -> {
            if (!resetting && !previous.trim().equals(current.trim())) {
                ++generation;
                overlay.setVisible(false);
                table.getSelectionModel().clearSelection();
                debounce.playFromStart();
            }
        });
        statusFilter.valueProperty().addListener((observable, previous, current) -> {
            if (!resetting) {
                firstPage(true);
            }
        });
    }

    public void resetFilters(Runnable resetAdditionalFilters) {
        resetting = true;
        try {
            resetAdditionalFilters.run();
            statusFilter.getSelectionModel().selectFirst();
            search.clear();
        } finally {
            resetting = false;
        }
        firstPage(true);
    }

    public void firstPage(boolean showOverlay) {
        if (resetting) {
            return;
        }
        // The caller owns this request, including whether to show the overlay.
        pagination.setOnPageChanged(null);
        try {
            pagination.setCurrentPage(0);
        } finally {
            pagination.setOnPageChanged(page -> load(page, true));
        }
        load(0, showOverlay);
    }

    public void refresh() {
        load(pagination.getCurrentPage(), false);
    }

    private void load(int page, boolean showOverlay) {
        debounce.stop();
        long request = ++generation;
        String keyword = search.getText().trim();
        StatusDTO status = statusFilter.getValue();
        int statusId = status == null ? -1 : status.getId();
        overlay.setVisible(showOverlay);
        table.getSelectionModel().clearSelection();
        int effectivePageSize = pagination.getPageSize();
        TaskUtil.executeSecure(null, permission, () -> query.load(keyword, statusId, page, effectivePageSize),
                result -> {
                    if (request == generation) {
                        showPage(result.getPagedData(), page, showOverlay);
                    }
                },
                error -> {
                    if (request == generation) {
                        TaskUtil.showFailure(error);
                    }
                },
                () -> {
                    if (request == generation) {
                        overlay.setVisible(false);
                    }
                });
    }

    private void showPage(PagedResponse<T> response, int page, boolean showOverlay) {
        if (page > 0 && response.getItems().isEmpty()) {
            firstPage(showOverlay);
            return;
        }
        int effectivePageSize = pagination.getPageSize();
        int pageCount = (int) Math.ceil((double) response.getTotalItems() / effectivePageSize);
        table.getItems().setAll(response.getItems());
        table.getSelectionModel().clearSelection();
        pagination.setPageCount(pageCount);
    }
}
