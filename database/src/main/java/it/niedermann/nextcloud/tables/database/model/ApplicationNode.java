package it.niedermann.nextcloud.tables.database.model;

import java.io.Serializable;

/// Table or view which is part of a [it.niedermann.nextcloud.tables.database.entity.TablesApplication]
///
/// @param permissions of everybody the application is shared with, combination of the constants of this class
public record ApplicationNode(
        long remoteId,
        boolean isView,
        int permissions
) implements Serializable {

    public static final int PERMISSION_READ = 1;
    public static final int PERMISSION_CREATE = 2;
    public static final int PERMISSION_UPDATE = 4;
    public static final int PERMISSION_DELETE = 8;
    /// Same default as in the web app
    public static final int DEFAULT_PERMISSIONS = PERMISSION_READ | PERMISSION_CREATE | PERMISSION_UPDATE;

    public boolean isSameNode(ApplicationNode node) {
        return node.remoteId() == remoteId && node.isView() == isView;
    }
}
