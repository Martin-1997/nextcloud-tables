package it.niedermann.nextcloud.tables.repository.query;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;

import it.niedermann.nextcloud.tables.database.model.FullTable;

/// Applies the search, filters and sorting of the user to an already loaded table. Therefore this works offline, too.
public class TableQueryProcessor {

    private final RowSorter rowSorter = new RowSorter();

    /// @param query ignored if it belongs to another table
    /// @return the given table if there is nothing to apply, a copy otherwise
    @NonNull
    public FullTable apply(@NonNull FullTable fullTable, @Nullable TableQuery query) {
        if (query == null || query.isEmpty() || query.tableId() != fullTable.getTable().getId()) {
            return fullTable;
        }

        final var filter = new RowFilter(fullTable.getAccount());
        final var columns = fullTable.getColumns();
        var rows = filter.filter(fullTable.getRows(), columns, List.of(query.filters()));
        rows = filter.search(rows, columns, query.search());
        if (!query.sort().isEmpty()) {
            rows = rowSorter.sort(rows, columns, query.sort());
        }

        final var result = new FullTable(fullTable);
        result.setRows(rows);
        result.setRowCount(rows.size());
        return result;
    }
}
