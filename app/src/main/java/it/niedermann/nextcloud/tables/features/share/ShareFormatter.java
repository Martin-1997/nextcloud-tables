package it.niedermann.nextcloud.tables.features.share;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import java.util.stream.Collectors;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.repository.share.Share;
import it.niedermann.nextcloud.tables.repository.share.SharePermission;

/// Describes shares in the language of the user
public class ShareFormatter {

    private ShareFormatter() {
        throw new UnsupportedOperationException("This class must not get instantiated");
    }

    @NonNull
    public static String getTitle(@NonNull Context context, @NonNull Share share) {
        return share.displayName().isEmpty() ? context.getString(getType(share)) : share.displayName();
    }

    /// @return type and granted permissions
    @NonNull
    public static String getDescription(@NonNull Context context, @NonNull Share share) {
        final var permissions = share.permissions().stream()
                .map(permission -> context.getString(getLabel(permission)))
                .collect(Collectors.joining(", "));
        final var type = context.getString(share.displayName().isEmpty() && share.hasPassword() ? R.string.share_password_protected : getType(share));
        return permissions.isEmpty() ? type : type + " · " + permissions;
    }

    @StringRes
    private static int getType(@NonNull Share share) {
        return switch (share.type()) {
            case USER -> R.string.share_type_user;
            case GROUP -> R.string.share_type_group;
            case TEAM -> R.string.share_type_team;
            case LINK -> R.string.share_link;
            case REMOTE -> R.string.share_type_remote;
            case UNKNOWN -> R.string.share_type_unknown;
        };
    }

    @StringRes
    public static int getLabel(@NonNull SharePermission permission) {
        return switch (permission) {
            case READ -> R.string.share_permission_read;
            case CREATE -> R.string.share_permission_create;
            case UPDATE -> R.string.share_permission_update;
            case DELETE -> R.string.share_permission_delete;
            case MANAGE -> R.string.share_permission_manage;
        };
    }
}
