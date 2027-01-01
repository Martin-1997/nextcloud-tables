package it.niedermann.nextcloud.tables.database.model;

import androidx.annotation.NonNull;

import java.io.Serializable;

/// @param columnRemoteId remote ID of the column or one of the `META_` constants of [SortRule]
/// @param value          plain value or a placeholder like `@me`, see [FilterPlaceholder]. Empty if the operator does not need a value.
public record FilterRule(
        long columnRemoteId,
        @NonNull FilterOperator operator,
        @NonNull String value
) implements Serializable {
}
