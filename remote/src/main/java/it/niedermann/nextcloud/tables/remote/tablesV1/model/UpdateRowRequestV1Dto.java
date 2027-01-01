package it.niedermann.nextcloud.tables.remote.tablesV1.model;

import androidx.annotation.Nullable;
import androidx.annotation.NonNull;

import com.google.gson.JsonElement;
import com.google.gson.annotations.JsonAdapter;

import java.io.Serializable;
import java.util.Map;

import it.niedermann.nextcloud.tables.remote.tablesV1.adapter.UpdateRowRequestV1Adapter;

@JsonAdapter(UpdateRowRequestV1Adapter.class)
public record UpdateRowRequestV1Dto(
        /// Required if the user has no access to the table itself
        @Nullable Long viewId,
        @NonNull Map<Long, JsonElement> data
) implements Serializable {
}
