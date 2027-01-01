package it.niedermann.nextcloud.tables.database.entity.attributes;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Ignore;

import java.io.Serializable;

/// Describes which rows can be linked by a cell
///
/// @param relationTargetType        [#TARGET_TABLE] or [#TARGET_VIEW]
/// @param relationTargetRemoteId    remote ID of the table or view
/// @param relationLabelColumnRemoteId remote ID of the column whose values are displayed
public record RelationAttributes(
        @Nullable String relationTargetType,
        @Nullable Long relationTargetRemoteId,
        @Nullable Long relationLabelColumnRemoteId
) implements Serializable {

    @NonNull
    public static final String TARGET_TABLE = "table";
    @NonNull
    public static final String TARGET_VIEW = "view";

    @Ignore
    public RelationAttributes() {
        this(null, null, null);
    }
}
