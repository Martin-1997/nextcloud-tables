package it.niedermann.nextcloud.tables.repository.notification;

import androidx.annotation.NonNull;

/// Reasons for sending notifications, each user can choose them separately for each table and view
public enum NotificationSetting {
    CONTENT("notify-row"),
    STRUCTURE("notify-column"),
    ASSIGNED("notify-assigned"),
    ;

    @NonNull
    public final String remoteKey;

    NotificationSetting(@NonNull String remoteKey) {
        this.remoteKey = remoteKey;
    }
}
