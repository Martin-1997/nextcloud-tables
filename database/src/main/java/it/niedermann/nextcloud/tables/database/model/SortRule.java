package it.niedermann.nextcloud.tables.database.model;

import java.io.Serializable;

/// @param columnRemoteId remote ID of the column or one of the `META_` constants
public record SortRule(
        long columnRemoteId,
        boolean descending
) implements Serializable {

    public static final long META_ID = -1;
    public static final long META_CREATED_BY = -2;
    public static final long META_LAST_EDIT_BY = -3;
    public static final long META_CREATED_AT = -4;
    public static final long META_LAST_EDIT_AT = -5;
}
