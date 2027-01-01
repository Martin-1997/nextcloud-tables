package it.niedermann.nextcloud.tables.repository.query;

import androidx.annotation.NonNull;

import java.io.Serializable;
import java.util.List;
import java.util.stream.Stream;

import it.niedermann.nextcloud.tables.database.model.FilterRule;
import it.niedermann.nextcloud.tables.database.model.SortRule;

/// Temporary search, filters and sorting chosen by the user
///
/// @param tableId local ID of the table this query belongs to
/// @param sort    replaces the sorting of the table unless empty
/// @param filters rows must match all of them
public record TableQuery(
        long tableId,
        @NonNull String search,
        @NonNull List<SortRule> sort,
        @NonNull List<FilterRule> filters
) implements Serializable {

    public TableQuery(long tableId) {
        this(tableId, "", List.of(), List.of());
    }

    public boolean isRestricting() {
        return !search.isBlank() || !filters.isEmpty();
    }

    public boolean isEmpty() {
        return !isRestricting() && sort.isEmpty();
    }

    @NonNull
    public TableQuery withSearch(@NonNull String search) {
        return new TableQuery(tableId, search, sort, filters);
    }

    /// Ascending → descending → sorting of the table
    @NonNull
    public TableQuery withNextSorting(long columnRemoteId) {
        final var current = sort.stream().filter(rule -> rule.columnRemoteId() == columnRemoteId).findAny();
        final List<SortRule> next = current
                .map(rule -> rule.descending() ? List.<SortRule>of() : List.of(new SortRule(columnRemoteId, true)))
                .orElseGet(() -> List.of(new SortRule(columnRemoteId, false)));
        return new TableQuery(tableId, search, next, filters);
    }

    @NonNull
    public TableQuery withoutSorting() {
        return new TableQuery(tableId, search, List.of(), filters);
    }

    @NonNull
    public TableQuery withFilter(@NonNull FilterRule filter) {
        return new TableQuery(tableId, search, sort, Stream.concat(filters.stream(), Stream.of(filter)).distinct().toList());
    }

    @NonNull
    public TableQuery withoutFilter(@NonNull FilterRule filter) {
        return new TableQuery(tableId, search, sort, filters.stream().filter(f -> !f.equals(filter)).toList());
    }
}
