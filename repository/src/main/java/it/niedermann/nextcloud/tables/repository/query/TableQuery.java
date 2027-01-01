package it.niedermann.nextcloud.tables.repository.query;

import androidx.annotation.Nullable;
import java.util.Objects;
import it.niedermann.nextcloud.tables.database.model.FullTable;
import androidx.annotation.NonNull;

import java.io.Serializable;
import java.util.List;
import java.util.stream.Stream;

import it.niedermann.nextcloud.tables.database.model.FilterRule;
import it.niedermann.nextcloud.tables.database.model.SortRule;

/// Temporary search, filters and sorting chosen by the user
///
/// @param tableId local ID of the table this query belongs to
/// @param viewId  local ID of the view this query belongs to, `null` for the table itself
/// @param sort    replaces the sorting of the table unless empty
/// @param filters rows must match all of them
public record TableQuery(
        long tableId,
        @Nullable Long viewId,
        @NonNull String search,
        @NonNull List<SortRule> sort,
        @NonNull List<FilterRule> filters
) implements Serializable {

    public TableQuery(long tableId) {
        this(tableId, null);
    }

    public TableQuery(long tableId, @Nullable Long viewId) {
        this(tableId, viewId, "", List.of(), List.of());
    }

    public boolean belongsTo(@NonNull FullTable fullTable) {
        final var view = fullTable.getView();
        return tableId == fullTable.getTable().getId() && Objects.equals(viewId, view == null ? null : view.getId());
    }

    public boolean isRestricting() {
        return !search.isBlank() || !filters.isEmpty();
    }

    public boolean isEmpty() {
        return !isRestricting() && sort.isEmpty();
    }

    @NonNull
    public TableQuery withSearch(@NonNull String search) {
        return new TableQuery(tableId, viewId, search, sort, filters);
    }

    /// Ascending → descending → sorting of the table
    @NonNull
    public TableQuery withNextSorting(long columnRemoteId) {
        final var current = sort.stream().filter(rule -> rule.columnRemoteId() == columnRemoteId).findAny();
        final List<SortRule> next = current
                .map(rule -> rule.descending() ? List.<SortRule>of() : List.of(new SortRule(columnRemoteId, true)))
                .orElseGet(() -> List.of(new SortRule(columnRemoteId, false)));
        return new TableQuery(tableId, viewId, search, next, filters);
    }

    @NonNull
    public TableQuery withoutSorting() {
        return new TableQuery(tableId, viewId, search, List.of(), filters);
    }

    @NonNull
    public TableQuery withFilter(@NonNull FilterRule filter) {
        return new TableQuery(tableId, viewId, search, sort, Stream.concat(filters.stream(), Stream.of(filter)).distinct().toList());
    }

    @NonNull
    public TableQuery withoutFilter(@NonNull FilterRule filter) {
        return new TableQuery(tableId, viewId, search, sort, filters.stream().filter(f -> !f.equals(filter)).toList());
    }
}
