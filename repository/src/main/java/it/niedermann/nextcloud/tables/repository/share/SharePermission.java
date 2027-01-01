package it.niedermann.nextcloud.tables.repository.share;

import androidx.annotation.NonNull;

public enum SharePermission {
    READ("read"),
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    MANAGE("manage"),
    ;

    @NonNull
    public final String remoteId;

    SharePermission(@NonNull String remoteId) {
        this.remoteId = remoteId;
    }
}
