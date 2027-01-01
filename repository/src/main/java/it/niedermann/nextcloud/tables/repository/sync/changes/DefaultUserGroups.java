package it.niedermann.nextcloud.tables.repository.sync.changes;

import androidx.annotation.NonNull;
import androidx.annotation.WorkerThread;

import java.util.HashSet;

import it.niedermann.nextcloud.tables.database.TablesDatabase;
import it.niedermann.nextcloud.tables.database.entity.DefaultValueUserGroupCrossRef;
import it.niedermann.nextcloud.tables.database.model.FullColumn;

/// Stores the default value of user/group columns
public class DefaultUserGroups {

    private DefaultUserGroups() {
        throw new UnsupportedOperationException("Do not instantiate this util class");
    }

    @WorkerThread
    public static void save(@NonNull TablesDatabase db, @NonNull FullColumn fullColumn) {
        final var column = fullColumn.getColumn();
        db.runInTransaction(() -> {
            final var userGroupIds = new HashSet<Long>();

            for (final var userGroup : fullColumn.getDefaultUserGroups()) {
                userGroup.setAccountId(column.getAccountId());
                userGroupIds.add(db.getUserGroupDao().upsertAndGetId(userGroup));
            }

            db.getDefaultValueUserGroupCrossRefDao().deleteExcept(column.getId(), userGroupIds);
            userGroupIds.stream()
                    .map(userGroupId -> new DefaultValueUserGroupCrossRef(column.getId(), userGroupId))
                    .forEach(db.getDefaultValueUserGroupCrossRefDao()::upsert);
        });
    }
}
