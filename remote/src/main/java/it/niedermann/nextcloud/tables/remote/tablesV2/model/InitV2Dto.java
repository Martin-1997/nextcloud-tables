package it.niedermann.nextcloud.tables.remote.tablesV2.model;

import androidx.annotation.Nullable;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/// @param views views that are shared with the user
public record InitV2Dto(
        @Nullable List<TableWithViews> tables,
        @Nullable List<ViewV2Dto> views
) {
    public record TableWithViews(
            @SerializedName("id")
            @Nullable Long remoteId,
            @Nullable List<ViewV2Dto> views
    ) {
    }
}
