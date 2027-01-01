package it.niedermann.nextcloud.tables.remote.tablesV1.model;

import androidx.annotation.NonNull;

/// @param nodeType     `table`, `view` or `context`
/// @param receiverType `user`, `group` or `circle`
public record CreateShareRequestV1Dto(
        long nodeId,
        @NonNull String nodeType,
        @NonNull String receiver,
        @NonNull String receiverType,
        boolean permissionRead,
        boolean permissionCreate,
        boolean permissionUpdate,
        boolean permissionDelete,
        boolean permissionManage
) {
}
