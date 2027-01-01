package it.niedermann.nextcloud.tables.remote.tablesV2.model;

import com.google.gson.annotations.SerializedName;

public record NotificationConfigV2Dto(
        @SerializedName("notify-row") boolean notifyRow,
        @SerializedName("notify-column") boolean notifyColumn,
        @SerializedName("notify-assigned") boolean notifyAssigned
) {
}
