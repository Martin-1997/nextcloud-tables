package it.niedermann.nextcloud.tables.repository.query;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import it.niedermann.nextcloud.tables.database.model.FullColumn;

public class ColumnOrder {

    private ColumnOrder() {
        throw new UnsupportedOperationException("Do not instantiate this util class");
    }

    /// @param remoteIds the desired order. Columns which are not contained (for example new ones) are appended.
    @NonNull
    public static List<FullColumn> apply(@NonNull List<FullColumn> columns, @Nullable List<Long> remoteIds) {
        if (remoteIds == null || remoteIds.isEmpty()) {
            return columns.stream().sorted().toList();
        }

        return columns.stream()
                .sorted(Comparator.comparingInt(column -> {
                    final var remoteId = column.getColumn().getRemoteId();
                    // Immutable lists do not accept null as argument
                    final int position = remoteId == null ? -1 : remoteIds.indexOf(remoteId);
                    return position < 0 ? Integer.MAX_VALUE : position;
                }))
                .toList();
    }

    /// Columns which are not known to the server can not be part of the order
    @NonNull
    public static List<Long> toRemoteIds(@NonNull List<FullColumn> columns, @NonNull List<Long> orderedColumnIds) {
        return orderedColumnIds.stream()
                .map(id -> columns.stream()
                        .map(FullColumn::getColumn)
                        .filter(column -> column.getId() == id)
                        .findAny()
                        .map(column -> column.getRemoteId())
                        .orElse(null))
                .filter(Objects::nonNull)
                .toList();
    }
}
