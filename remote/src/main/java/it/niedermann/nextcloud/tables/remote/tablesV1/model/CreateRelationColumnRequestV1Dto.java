package it.niedermann.nextcloud.tables.remote.tablesV1.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.JsonElement;

/// There is no dedicated endpoint for relation columns in the V2 API
///
/// @since 2.2.1
public record CreateRelationColumnRequestV1Dto(
        long tableId,
        @NonNull String title,
        @NonNull String type,
        @NonNull String subtype,
        boolean mandatory,
        @Nullable String description,
        @NonNull JsonElement customSettings
) {
}
