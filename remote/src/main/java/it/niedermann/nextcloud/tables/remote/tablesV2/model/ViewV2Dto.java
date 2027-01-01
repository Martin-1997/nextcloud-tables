package it.niedermann.nextcloud.tables.remote.tablesV2.model;

import it.niedermann.nextcloud.tables.remote.shared.model.RemoteDto;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.JsonElement;
import com.google.gson.annotations.SerializedName;

import java.util.List;


/// Used by version 1 and 2 of the API
public record ViewV2Dto(
        @SerializedName("id")
        @Nullable Long remoteId,
        @Nullable Long tableId,
        @Nullable String title,
        @Nullable String emoji,
        @Nullable Boolean favorite,
        @Nullable Boolean isShared,
        @Nullable OnSharePermissionV2Dto onSharePermissions,
        /// IDs of the columns, replaced by [#columnSettings]
        @Nullable List<Long> columns,
        @Nullable List<ViewColumnV2Dto> columnSettings,
        @Nullable List<SortRuleV2Dto> sort,
        /// Empty if the user is not allowed to know the filter
        @Nullable JsonElement filter,
        /// @since 2.4.0
        @Nullable String layout,
        /// @since 2.4.0
        @Nullable ViewSettingsV2Dto viewSettings
) implements RemoteDto {

    public record ViewColumnV2Dto(
            long columnId,
            int order,
            @Nullable Boolean readonly,
            @Nullable Boolean mandatory
    ) {
    }

    public record ViewSettingsV2Dto(
            @Nullable Long cardBackgroundSource,
            @Nullable Long cardTitleSource
    ) {
    }

    @NonNull
    @Override
    public String toString() {
        return String.valueOf(title);
    }
}
