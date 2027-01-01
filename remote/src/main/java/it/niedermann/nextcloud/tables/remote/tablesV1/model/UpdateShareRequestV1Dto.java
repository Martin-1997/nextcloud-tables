package it.niedermann.nextcloud.tables.remote.tablesV1.model;

import androidx.annotation.NonNull;

/// @param permissionType `read`, `create`, `update`, `delete` or `manage`
public record UpdateShareRequestV1Dto(
        @NonNull String permissionType,
        boolean permissionValue
) {
}
