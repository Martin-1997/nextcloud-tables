package it.niedermann.nextcloud.tables.repository.activity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.Serializable;

import it.niedermann.nextcloud.tables.database.entity.Row;
import it.niedermann.nextcloud.tables.database.entity.SavedView;
import it.niedermann.nextcloud.tables.database.entity.Table;
import it.niedermann.nextcloud.tables.remote.ocs.model.OcsActivity;

/// Something whose activities can be displayed
public record ActivityTarget(
        @NonNull Type type,
        long remoteId,
        @NonNull String title
) implements Serializable {

    public enum Type {
        TABLE,
        VIEW,
        ROW,
    }

    /// @param view the displayed view, `null` if the table itself is displayed
    /// @throws NullPointerException if the table or view is not synchronized yet
    @NonNull
    public static ActivityTarget of(@NonNull Table table, @Nullable SavedView view) {
        return view == null
                ? new ActivityTarget(Type.TABLE, table.getRemoteId(), table.getTitle())
                : new ActivityTarget(Type.VIEW, view.getRemoteId(), view.getTitle());
    }

    /// @throws NullPointerException if the row is not synchronized yet
    @NonNull
    public static ActivityTarget of(@NonNull Table table, @NonNull Row row) {
        return new ActivityTarget(Type.ROW, row.getRemoteId(), table.getTitle());
    }

    /// Activities of a table include the ones of its rows and columns but not the ones of its views
    public boolean matches(@NonNull OcsActivity activity) {
        return switch (type) {
            case TABLE -> hasId(activity, "table") && activity.getParameterId("view").isEmpty();
            case VIEW -> hasId(activity, "view");
            case ROW -> hasId(activity, "row");
        };
    }

    private boolean hasId(@NonNull OcsActivity activity, @NonNull String parameter) {
        return activity.getParameterId(parameter).filter(id -> id.equals(String.valueOf(remoteId))).isPresent();
    }
}
