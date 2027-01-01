package it.niedermann.nextcloud.tables.remote.tablesV2.model;

import androidx.annotation.NonNull;

/// @param newOwnerType only users are supported
public record TransferContextRequestV2Dto(
        @NonNull String newOwnerId,
        int newOwnerType
) {

    public static final int OWNER_TYPE_USER = 0;
}
