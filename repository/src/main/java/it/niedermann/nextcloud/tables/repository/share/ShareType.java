package it.niedermann.nextcloud.tables.repository.share;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

public enum ShareType {
    USER("user"),
    GROUP("group"),
    TEAM("circle"),
    LINK("link"),
    /// Users of other servers
    REMOTE("remote"),
    UNKNOWN(""),
    ;

    @NonNull
    public final String remoteId;

    ShareType(@NonNull String remoteId) {
        this.remoteId = remoteId;
    }

    @NonNull
    public static ShareType findByRemoteId(@Nullable String remoteId) {
        return Stream.of(values()).filter(type -> Objects.equals(type.remoteId, remoteId)).findAny().orElse(UNKNOWN);
    }

    /// @return permissions which can be granted
    @NonNull
    public List<SharePermission> getSupportedPermissions() {
        return Stream.of(SharePermission.values())
                .filter(permission -> this != LINK || permission != SharePermission.MANAGE)
                .toList();
    }
}
