package it.niedermann.nextcloud.tables.remote.tablesV2.model;

import androidx.annotation.NonNull;

public record TransferTableRequestV2Dto(
        @NonNull String newOwnerUserId
) {
}
