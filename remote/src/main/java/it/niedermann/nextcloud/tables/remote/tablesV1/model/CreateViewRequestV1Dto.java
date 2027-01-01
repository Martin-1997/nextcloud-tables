package it.niedermann.nextcloud.tables.remote.tablesV1.model;

import androidx.annotation.NonNull;

public record CreateViewRequestV1Dto(
        @NonNull String title,
        @NonNull String emoji
) {
}
