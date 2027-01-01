package it.niedermann.nextcloud.tables.repository.share;

import androidx.annotation.NonNull;

import java.io.Serializable;

import it.niedermann.nextcloud.tables.database.entity.SavedView;
import it.niedermann.nextcloud.tables.database.entity.Table;

/// Table or view which can be shared
public record ShareTarget(
        long remoteId,
        boolean isView,
        @NonNull String title
) implements Serializable {

    /// @throws NullPointerException if the table is not synchronized yet
    @NonNull
    public static ShareTarget of(@NonNull Table table) {
        return new ShareTarget(table.getRemoteId(), false, table.getTitle());
    }

    /// @throws NullPointerException if the view is not synchronized yet
    @NonNull
    public static ShareTarget of(@NonNull SavedView view) {
        return new ShareTarget(view.getRemoteId(), true, view.getTitle());
    }
}
