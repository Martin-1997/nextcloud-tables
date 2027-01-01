package it.niedermann.nextcloud.tables.repository.share;

import androidx.annotation.NonNull;

import java.io.Serializable;

import it.niedermann.nextcloud.tables.database.entity.SavedView;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.database.entity.TablesApplication;

/// Table or view which can be shared
public record ShareTarget(
        long remoteId,
        @NonNull Type type,
        @NonNull String title
) implements Serializable {

    /// @throws NullPointerException if the table is not synchronized yet
    @NonNull
    public static ShareTarget of(@NonNull Table table) {
        return new ShareTarget(table.getRemoteId(), Type.TABLE, table.getTitle());
    }

    /// @throws NullPointerException if the view is not synchronized yet
    @NonNull
    public static ShareTarget of(@NonNull SavedView view) {
        return new ShareTarget(view.getRemoteId(), Type.VIEW, view.getTitle());
    }

    /// @throws NullPointerException if the application is not synchronized yet
    @NonNull
    public static ShareTarget of(@NonNull TablesApplication application) {
        return new ShareTarget(application.getRemoteId(), Type.APPLICATION, application.getName());
    }

    public boolean isView() {
        return type == Type.VIEW;
    }

    public boolean isApplication() {
        return type == Type.APPLICATION;
    }

    public enum Type {
        TABLE("table"),
        VIEW("view"),
        APPLICATION("context"),
        ;

        @NonNull
        public final String remoteId;

        Type(@NonNull String remoteId) {
            this.remoteId = remoteId;
        }
    }
}
