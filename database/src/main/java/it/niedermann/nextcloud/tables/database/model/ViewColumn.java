package it.niedermann.nextcloud.tables.database.model;

import java.io.Serializable;

/// Column of a view in its position
///
/// @param readonly  the value can not be changed using the view
/// @param mandatory a value is required when using the view
public record ViewColumn(
        long columnRemoteId,
        boolean readonly,
        boolean mandatory
) implements Serializable {

    public ViewColumn(long columnRemoteId) {
        this(columnRemoteId, false, false);
    }
}
