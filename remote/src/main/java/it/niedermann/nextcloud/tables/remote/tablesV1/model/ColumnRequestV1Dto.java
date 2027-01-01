package it.niedermann.nextcloud.tables.remote.tablesV1.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.annotations.SerializedName;

import java.util.List;

public record ColumnRequestV1Dto(
        @Nullable String title,
        boolean mandatory,
        @Nullable String description,

        @Nullable String textDefault,
        @Nullable String textAllowedPattern,
        @Nullable Integer textMaxLength,

        @Nullable Double numberDefault,
        @Nullable String numberPrefix,
        @Nullable String numberSuffix,
        @Nullable Double numberMin,
        @Nullable Double numberMax,
        @Nullable Integer numberDecimals,

        @Nullable String datetimeDefault,

        // Yes, selection default and options are a double-encoded JSON string. No, I don't know why.
        @Nullable String selectionDefault,
        @Nullable String selectionOptions,

        @Nullable List<UserGroupV1Dto> usergroupDefault,
        @Nullable Boolean usergroupMultipleItems,
        @Nullable Boolean usergroupSelectUsers,
        @Nullable Boolean usergroupSelectGroups,
        @Nullable Boolean usergroupSelectTeams,
        @Nullable Boolean usergroupShowUserStatus,

        /// Not supported by this app, see [#withUnsupportedProperties]
        @Nullable Boolean textUnique,
        /// Not supported by this app, see [#withUnsupportedProperties]
        @Nullable JsonElement customSettings

) {

    /// @param remoteColumn the current state of the column on the server
    @NonNull
    public ColumnRequestV1Dto withUnsupportedProperties(@NonNull JsonObject remoteColumn) {
        final var remoteTextUnique = remoteColumn.get("textUnique");
        final var remoteCustomSettings = remoteColumn.get("customSettings");
        return new ColumnRequestV1Dto(
                title, mandatory, description,
                textDefault, textAllowedPattern, textMaxLength,
                numberDefault, numberPrefix, numberSuffix, numberMin, numberMax, numberDecimals,
                datetimeDefault,
                selectionDefault, selectionOptions,
                usergroupDefault, usergroupMultipleItems, usergroupSelectUsers, usergroupSelectGroups, usergroupSelectTeams, usergroupShowUserStatus,
                remoteTextUnique == null || remoteTextUnique.isJsonNull() ? null : remoteTextUnique.getAsBoolean(),
                remoteCustomSettings == null || remoteCustomSettings.isJsonNull() ? null : remoteCustomSettings);
    }

    public record UserGroupV1Dto(
            @SerializedName("id")
            String remoteId,
            @NonNull
            String key,
            EUserGroupTypeV1Dto type

    ) {
    }
}
