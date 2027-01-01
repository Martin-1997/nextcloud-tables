package it.niedermann.nextcloud.tables.repository.query;

import androidx.annotation.NonNull;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import it.niedermann.nextcloud.tables.database.entity.OnSharePermission;
import it.niedermann.nextcloud.tables.database.entity.SavedView;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.model.FullColumn;
import it.niedermann.nextcloud.tables.database.model.FullRow;
import it.niedermann.nextcloud.tables.database.model.FullTable;
import it.niedermann.nextcloud.tables.database.model.ViewColumn;
import it.niedermann.nextcloud.tables.database.model.ViewFilter;

/// Applies a [SavedView] to its table. Works offline, too.
public class ViewProcessor {

    private final RowSorter rowSorter = new RowSorter();

    /// @return copy with the rows, columns, title and permissions of the view
    @NonNull
    public FullTable apply(@NonNull FullTable fullTable, @NonNull SavedView view) {
        final var allColumns = fullTable.getColumns();
        final var rows = filter(fullTable, view);

        final var result = new FullTable(fullTable);
        result.setView(view);
        result.setTable(toTable(fullTable.getTable(), view));
        result.setColumns(getColumns(allColumns, view));
        result.setRows(rowSorter.sort(rows, allColumns, view.getSort()));
        result.setRowCount(rows.size());
        return result;
    }

    @NonNull
    private List<FullRow> filter(@NonNull FullTable fullTable, @NonNull SavedView view) {
        if (view.getRowRemoteIds() == null) {
            return new RowFilter(fullTable.getAccount()).filter(fullTable.getRows(), fullTable.getColumns(), ViewFilter.parse(view.getFilter()));
        }

        // The user does not know the filter, only the server can tell which rows belong to the view
        final var rowRemoteIds = Set.copyOf(view.getRowRemoteIds());
        return fullTable.getRows().stream()
                .filter(row -> Objects.equals(row.getRow().getCreatedInView(), view.getId())
                        || row.getRow().getRemoteId() != null && rowRemoteIds.contains(row.getRow().getRemoteId()))
                .toList();
    }

    /// @return columns of the view in their order, all columns if the view does not restrict them
    @NonNull
    public static List<FullColumn> getColumns(@NonNull List<FullColumn> columns, @NonNull SavedView view) {
        // Meta data like the creation date have negative IDs and can't be displayed
        final Map<Long, ViewColumn> viewColumns = Optional.ofNullable(view.getColumns()).orElseGet(List::of).stream()
                .filter(column -> column.columnRemoteId() >= 0)
                .collect(Collectors.toMap(ViewColumn::columnRemoteId, Function.identity(), (a, b) -> a));

        if (viewColumns.isEmpty()) {
            return columns;
        }

        final var order = view.getColumns().stream().map(ViewColumn::columnRemoteId).toList();
        return columns.stream()
                .filter(column -> column.getColumn().getRemoteId() != null && viewColumns.containsKey(column.getColumn().getRemoteId()))
                .sorted(Comparator.comparingInt(column -> order.indexOf(column.getColumn().getRemoteId())))
                .toList();
    }

    /// Columns can only be managed by users who have access to the table itself.
    @NonNull
    public static Table toTable(@NonNull Table table, @NonNull SavedView view) {
        final var permission = new OnSharePermission();
        permission.setRead(true);
        permission.setCreate(view.hasCreatePermission());
        permission.setUpdate(view.hasUpdatePermission());
        permission.setDelete(view.hasDeletePermission());
        permission.setManage(!table.isViewOnly() && table.hasManagePermission());

        final var result = new Table(table);
        result.setTitle(view.getTitle());
        result.setEmoji(view.getEmoji());
        result.setShared(true);
        result.setOnSharePermission(permission);
        return result;
    }
}
