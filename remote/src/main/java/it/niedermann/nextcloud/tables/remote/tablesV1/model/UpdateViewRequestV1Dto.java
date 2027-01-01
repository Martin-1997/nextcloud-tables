package it.niedermann.nextcloud.tables.remote.tablesV1.model;

import androidx.annotation.NonNull;

import com.google.gson.JsonObject;

/// @param data only the properties which should be changed
public record UpdateViewRequestV1Dto(
        @NonNull JsonObject data
) {
}
