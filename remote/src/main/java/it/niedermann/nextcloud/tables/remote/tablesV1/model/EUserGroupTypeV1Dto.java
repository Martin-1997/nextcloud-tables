package it.niedermann.nextcloud.tables.remote.tablesV1.model;

import androidx.annotation.NonNull;

import com.google.gson.annotations.SerializedName;

import java.util.NoSuchElementException;

public enum EUserGroupTypeV1Dto {
    USER(0),
    GROUP(1),
    /// Differs from the share type `7` which is used by the sharing and autocomplete API
    CIRCLE(2),
    ;

    @SerializedName("id")
    private final int remoteId;

    EUserGroupTypeV1Dto(int remoteId) {
        this.remoteId = remoteId;
    }

    public int getRemoteId() {
        return remoteId;
    }

    @NonNull
    public static EUserGroupTypeV1Dto findByRemoteId(int remoteId) {
        for (final var value : values()) {
            if (value.getRemoteId() == remoteId) {
                return value;
            }
        }

        throw new NoSuchElementException("Could not find " + EUserGroupTypeV1Dto.class.getSimpleName() + " with remoteId " + remoteId);
    }
}
