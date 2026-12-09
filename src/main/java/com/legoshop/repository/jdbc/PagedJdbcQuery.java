package com.legoshop.repository.jdbc;

import com.legoshop.dto.PagedResponse;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;

import java.util.ArrayList;
import java.util.List;

public final class PagedJdbcQuery {
    private PagedJdbcQuery() {
    }

    /**
     * Executes a sorted query that selects COUNT(*) OVER() AS total_count.
     * An empty page beyond the result set has no row carrying the count.
     */
    public static <T> PagedResponse<T> query(String sql, MapSqlParameterSource filters,
            int pageIndex, int pageSize, RowMapper<T> mapper) {
        filters.addValue("pageSize", pageSize)
                .addValue("offset", (long) pageIndex * pageSize);
        return LegacyConnectionBridge.getInstance().namedJdbc().query(
                sql + " LIMIT :pageSize OFFSET :offset", filters, rows -> {
                    List<T> items = new ArrayList<>();
                    int total = 0;
                    while (rows.next()) {
                        if (items.isEmpty()) {
                            total = rows.getInt("total_count");
                        }
                        items.add(mapper.mapRow(rows, items.size()));
                    }
                    return new PagedResponse<>(items, total, pageIndex, pageSize);
                });
    }
}
