package it.niedermann.nextcloud.tables.features.application;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import java.util.stream.Collectors;
import java.util.stream.IntStream;

import it.niedermann.nextcloud.tables.R;
import it.niedermann.nextcloud.tables.database.model.ApplicationNode;

class ApplicationFormatter {

    /// Reading is always allowed and therefore not editable
    static final int[] EDITABLE_PERMISSIONS = {
            ApplicationNode.PERMISSION_CREATE,
            ApplicationNode.PERMISSION_UPDATE,
            ApplicationNode.PERMISSION_DELETE
    };

    private ApplicationFormatter() {
        throw new UnsupportedOperationException("This class must not get instantiated");
    }

    @NonNull
    static String getTitle(@NonNull ApplicationItem item) {
        return item.emoji().isEmpty() ? item.title() : item.emoji() + " " + item.title();
    }

    @NonNull
    static String getPermissions(@NonNull Context context, @NonNull ApplicationNode node) {
        return IntStream.concat(IntStream.of(ApplicationNode.PERMISSION_READ), IntStream.of(EDITABLE_PERMISSIONS))
                .filter(permission -> (node.permissions() & permission) != 0)
                .mapToObj(permission -> context.getString(getLabel(permission)))
                .collect(Collectors.joining(", "));
    }

    @StringRes
    static int getLabel(int permission) {
        return switch (permission) {
            case ApplicationNode.PERMISSION_READ -> R.string.share_permission_read;
            case ApplicationNode.PERMISSION_CREATE -> R.string.share_permission_create;
            case ApplicationNode.PERMISSION_UPDATE -> R.string.share_permission_update;
            case ApplicationNode.PERMISSION_DELETE -> R.string.share_permission_delete;
            default -> throw new IllegalArgumentException("Unknown permission: " + permission);
        };
    }
}
