package it.niedermann.nextcloud.tables.remote.tablesV2.model;

import androidx.annotation.NonNull;

import java.util.List;

/// Creates or updates an application
public record ContextRequestV2Dto(
        @NonNull String name,
        @NonNull String iconName,
        @NonNull String description,
        @NonNull List<NodeV2Dto> nodes
) {

    /// @param type see [ENodeTypeV2Dto#id]
    public record NodeV2Dto(
            long id,
            int type,
            int permissions,
            int order
    ) {
    }
}
