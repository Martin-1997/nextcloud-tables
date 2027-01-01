package it.niedermann.nextcloud.tables.remote.tablesV1.model;

import androidx.annotation.Nullable;

/// @param receiverType `user`, `group`, `circle`, `link` or `remote`
/// @param token        only available for links
/// @param password     not the actual password, but any value if there is one
public record ShareV1Dto(
        long id,
        @Nullable String receiver,
        @Nullable String receiverDisplayName,
        @Nullable String receiverType,
        @Nullable String token,
        @Nullable String password,
        boolean permissionRead,
        boolean permissionCreate,
        boolean permissionUpdate,
        boolean permissionDelete,
        boolean permissionManage
) {
}
